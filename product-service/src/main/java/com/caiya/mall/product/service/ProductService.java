package com.caiya.mall.product.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 商品业务逻辑：前台查询、后台管理、内部扣/恢复库存。
 *
 * 商品详情用 cache-aside：先查 Redis，未命中查 MySQL 并回填（TTL 10 分钟）；
 * 商品被改/删/扣库存后删缓存，让下一次查询拿到最新数据
 * （删缓存而不是改缓存，避免并发写脏数据）。
 */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    // v2：ProductResponse 新增 description/sales 后换 key，避免读到旧结构缓存
    private static final String CACHE_KEY_PREFIX = "mall:product:v2:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private static final String PRODUCT_COLUMNS =
            "p.id, p.category_id, c.name AS category_name, p.name, p.subtitle, "
                    + "p.price, p.stock, p.image_url, p.status, p.description, "
                    + "COALESCE(p.sales, 0) AS sales";
    private static final String PRODUCT_FROM =
            " FROM t_product p LEFT JOIN t_category c ON c.id = p.category_id";

    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ProductService(JdbcTemplate jdbcTemplate,
                          StringRedisTemplate redisTemplate,
                          ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    // ---------- 前台查询 ----------

    public List<CategoryResponse> listCategories() {
        return jdbcTemplate.query(
                "SELECT id, name, sort FROM t_category ORDER BY sort ASC, id ASC",
                (rs, rowNum) -> new CategoryResponse(
                        rs.getLong("id"), rs.getString("name"), rs.getInt("sort")));
    }

    /**
     * 商品分页。onlyOnShelf=true 是前台（只看上架），false 是后台（全部含下架）。
     * categoryId/keyword 为空表示不按该条件过滤。
     */
    public PageResponse<ProductResponse> pageProducts(int page, int size,
                                                      Long categoryId, String keyword,
                                                      boolean onlyOnShelf) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);

        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (onlyOnShelf) {
            where.append(" AND p.status = 1");
        }
        if (categoryId != null) {
            where.append(" AND p.category_id = ?");
            args.add(categoryId);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND p.name LIKE ?");
            args.add("%" + keyword.trim() + "%");
        }

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*)" + PRODUCT_FROM + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(safeSize);
        pageArgs.add((safePage - 1) * safeSize);
        List<ProductResponse> records = jdbcTemplate.query(
                "SELECT " + PRODUCT_COLUMNS + PRODUCT_FROM + where
                        + " ORDER BY p.id DESC LIMIT ? OFFSET ?",
                this::mapProduct, pageArgs.toArray());
        return new PageResponse<>(total == null ? 0 : total, records);
    }

    /** 商品详情（前台）：下架或不存在 404，结果走 Redis 缓存。 */
    public ProductResponse getProductDetail(Long id) {
        String key = CACHE_KEY_PREFIX + id;
        String cached = redisTemplate.opsForValue().get(key);
        if (cached != null) {
            try {
                log.debug("商品缓存命中 id={}", id);
                return objectMapper.readValue(cached, ProductResponse.class);
            } catch (JsonProcessingException e) {
                // 缓存内容损坏就删掉，走数据库重建
                log.warn("商品缓存解析失败，删除缓存 id={}", id, e);
                redisTemplate.delete(key);
            }
        }
        List<ProductResponse> list = jdbcTemplate.query(
                "SELECT " + PRODUCT_COLUMNS + PRODUCT_FROM + " WHERE p.id = ? AND p.status = 1",
                this::mapProduct, id);
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在或已下架: " + id);
        }
        ProductResponse product = list.get(0);
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(product), CACHE_TTL);
        } catch (JsonProcessingException e) {
            log.warn("商品缓存回填失败 id={}", id, e);
        }
        return product;
    }

    // ---------- 后台管理 ----------

    @Transactional(rollbackFor = Exception.class)
    public ProductResponse createProduct(ProductRequest request) {
        requireFieldsForCreate(request);
        requireCategoryExists(request.categoryId());
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO t_product (category_id, name, subtitle, price, stock, image_url, status, "
                            + "description, sales) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, request.categoryId());
            ps.setString(2, request.name().trim());
            ps.setString(3, request.subtitle());
            ps.setBigDecimal(4, request.price());
            ps.setInt(5, request.stock() == null ? 0 : request.stock());
            ps.setString(6, request.imageUrl());
            ps.setInt(7, request.status() == null ? 1 : request.status());
            ps.setString(8, request.description());
            return ps;
        }, keyHolder);
        Long id = keyHolder.getKey().longValue();
        log.info("后台创建商品 id={} name={}", id, request.name());
        return findProductById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProductResponse updateProduct(Long id, ProductRequest request) {
        ProductResponse existing = findProductById(id);
        // 没传的字段保持原值，方便后台只改价格/库存等单个字段
        Long categoryId = request.categoryId() == null ? existing.categoryId() : request.categoryId();
        requireCategoryExists(categoryId);
        jdbcTemplate.update(
                "UPDATE t_product SET category_id = ?, name = ?, subtitle = ?, price = ?, "
                        + "stock = ?, image_url = ?, status = ?, description = ? WHERE id = ?",
                categoryId,
                request.name() == null || request.name().isBlank() ? existing.name() : request.name().trim(),
                request.subtitle() == null ? existing.subtitle() : request.subtitle(),
                request.price() == null ? existing.price() : request.price(),
                request.stock() == null ? existing.stock() : request.stock(),
                request.imageUrl() == null ? existing.imageUrl() : request.imageUrl(),
                request.status() == null ? existing.status() : request.status(),
                request.description() == null ? existing.description() : request.description(),
                id);
        deleteProductCache(id);
        log.info("后台更新商品 id={}", id);
        return findProductById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteProduct(Long id) {
        int rows = jdbcTemplate.update("DELETE FROM t_product WHERE id = ?", id);
        if (rows == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在: " + id);
        }
        deleteProductCache(id);
        log.info("后台删除商品 id={}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public CategoryResponse createCategory(CategoryRequest request) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO t_category (name, sort) VALUES (?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, request.name().trim());
            ps.setInt(2, request.sort() == null ? 0 : request.sort());
            return ps;
        }, keyHolder);
        Long id = keyHolder.getKey().longValue();
        return new CategoryResponse(id, request.name().trim(),
                request.sort() == null ? 0 : request.sort());
    }

    @Transactional(rollbackFor = Exception.class)
    public CategoryResponse updateCategory(Long id, CategoryRequest request) {
        List<CategoryResponse> list = jdbcTemplate.query(
                "SELECT id, name, sort FROM t_category WHERE id = ?",
                (rs, rowNum) -> new CategoryResponse(
                        rs.getLong("id"), rs.getString("name"), rs.getInt("sort")),
                id);
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "分类不存在: " + id);
        }
        CategoryResponse existing = list.get(0);
        String name = request.name() == null || request.name().isBlank()
                ? existing.name() : request.name().trim();
        int sort = request.sort() == null ? existing.sort() : request.sort();
        jdbcTemplate.update("UPDATE t_category SET name = ?, sort = ? WHERE id = ?", name, sort, id);
        // 分类名进了商品详情缓存，改名后清掉全部商品缓存避免展示旧分类名
        deleteAllProductCaches();
        return new CategoryResponse(id, name, sort);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        Long referenced = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_product WHERE category_id = ?", Long.class, id);
        if (referenced != null && referenced > 0) {
            throw new IllegalArgumentException("该分类下还有商品，不能删除");
        }
        int rows = jdbcTemplate.update("DELETE FROM t_category WHERE id = ?", id);
        if (rows == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "分类不存在: " + id);
        }
    }

    // ---------- 内部接口（订单服务调用） ----------

    /**
     * 批量扣库存。逐个条件 UPDATE（stock >= count）原子判断并扣减，防并发超卖；
     * 任一商品不足抛异常，@Transactional 让已扣的也回滚。
     * 不加 @GlobalTransactional：全局事务由订单服务发起，XID 随请求头传播过来，
     * 这里作为 Seata 分支事务参与，本地事务成立才能生成 undo_log。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deductStock(List<StockItem> items) {
        for (Map.Entry<Long, Integer> entry : aggregate(items).entrySet()) {
            int rows = jdbcTemplate.update(
                    "UPDATE t_product SET stock = stock - ?, sales = COALESCE(sales, 0) + ? "
                            + "WHERE id = ? AND status = 1 AND stock >= ?",
                    entry.getValue(), entry.getValue(), entry.getKey(), entry.getValue());
            if (rows == 0) {
                throw new IllegalStateException("库存不足或商品不存在/已下架: " + entry.getKey());
            }
            deleteProductCache(entry.getKey());
        }
        log.info("扣库存成功 items={}", items);
    }

    /** 恢复库存（取消订单/支付失败时订单服务调用），逻辑与扣库存对称。 */
    @Transactional(rollbackFor = Exception.class)
    public void restoreStock(List<StockItem> items) {
        for (Map.Entry<Long, Integer> entry : aggregate(items).entrySet()) {
            int rows = jdbcTemplate.update(
                    "UPDATE t_product SET stock = stock + ?, sales = GREATEST(COALESCE(sales, 0) - ?, 0) "
                            + "WHERE id = ?",
                    entry.getValue(), entry.getValue(), entry.getKey());
            if (rows == 0) {
                throw new IllegalStateException("商品不存在: " + entry.getKey());
            }
            deleteProductCache(entry.getKey());
        }
        log.info("恢复库存成功 items={}", items);
    }

    /** 按 id 批量查商品（供订单服务下单前查价/校验），保持入参顺序，不存在的 id 不返回。 */
    public List<BatchProductResponse> batchProducts(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        String placeholders = ids.stream().map(id -> "?").collect(Collectors.joining(","));
        List<BatchProductResponse> list = jdbcTemplate.query(
                "SELECT p.id, p.name, p.price, p.stock, p.image_url, p.status, p.category_id, c.name AS category_name "
                        + "FROM t_product p LEFT JOIN t_category c ON c.id = p.category_id WHERE p.id IN ("
                        + placeholders + ")",
                (rs, rowNum) -> new BatchProductResponse(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getBigDecimal("price"),
                        rs.getInt("stock"),
                        rs.getString("image_url"),
                        rs.getInt("status"),
                        rs.getLong("category_id"),
                        rs.getString("category_name")),
                ids.toArray());
        Map<Long, BatchProductResponse> byId = list.stream()
                .collect(Collectors.toMap(BatchProductResponse::id, p -> p));
        List<BatchProductResponse> result = new ArrayList<>();
        for (Long id : ids) {
            BatchProductResponse product = byId.get(id);
            if (product != null) {
                result.add(product);
            }
        }
        return result;
    }


    // ---------- 热门推荐 / 搜索建议 ----------

    /** 热门商品：按销量倒序（同销量新品优先），只返回上架商品。 */
    public List<ProductResponse> hotProducts(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 50);
        return jdbcTemplate.query(
                "SELECT " + PRODUCT_COLUMNS + PRODUCT_FROM
                        + " WHERE p.status = 1 ORDER BY COALESCE(p.sales, 0) DESC, p.id DESC LIMIT ?",
                this::mapProduct, safeLimit);
    }

    /** 搜索建议：按关键词模糊匹配上架商品名，最多 8 个。 */
    public List<String> suggestNames(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        return jdbcTemplate.queryForList(
                "SELECT name FROM t_product WHERE status = 1 AND name LIKE ? "
                        + "ORDER BY COALESCE(sales, 0) DESC, id DESC LIMIT 8",
                String.class, "%" + keyword.trim() + "%");
    }

    // ---------- 收藏 ----------

    /** 收藏商品（重复收藏幂等成功，靠唯一键 + INSERT IGNORE）。 */
    public void addFavorite(Long userId, Long productId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_product WHERE id = ? AND status = 1", Long.class, productId);
        if (count == null || count == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在或已下架: " + productId);
        }
        jdbcTemplate.update(
                "INSERT IGNORE INTO t_favorite (user_id, product_id) VALUES (?, ?)",
                userId, productId);
    }

    /** 取消收藏（未收藏过也成功，幂等）。 */
    public void removeFavorite(Long userId, Long productId) {
        jdbcTemplate.update(
                "DELETE FROM t_favorite WHERE user_id = ? AND product_id = ?", userId, productId);
    }

    public boolean isFavorited(Long userId, Long productId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_favorite WHERE user_id = ? AND product_id = ?",
                Long.class, userId, productId);
        return count != null && count > 0;
    }

    /** 我的收藏分页（结构与商品分页一致），按收藏时间倒序；已下架商品也展示以便用户清理。 */
    public PageResponse<ProductResponse> pageFavorites(Long userId, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_favorite f JOIN t_product p ON p.id = f.product_id "
                        + "WHERE f.user_id = ?",
                Long.class, userId);
        List<ProductResponse> records = jdbcTemplate.query(
                "SELECT " + PRODUCT_COLUMNS
                        + " FROM t_favorite f JOIN t_product p ON p.id = f.product_id "
                        + "LEFT JOIN t_category c ON c.id = p.category_id "
                        + "WHERE f.user_id = ? ORDER BY f.create_time DESC, f.id DESC LIMIT ? OFFSET ?",
                this::mapProduct, userId, safeSize, (safePage - 1) * safeSize);
        return new PageResponse<>(total == null ? 0 : total, records);
    }

    // ---------- 评价 ----------

    /** 商品评价分页 + 平均分（无评价时 avgRating=0）。 */
    public ReviewPageResponse pageReviews(Long productId, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_review WHERE product_id = ?", Long.class, productId);
        Double avg = jdbcTemplate.queryForObject(
                "SELECT AVG(rating) FROM t_review WHERE product_id = ?", Double.class, productId);
        List<ReviewResponse> records = jdbcTemplate.query(
                "SELECT r.id, r.product_id, p.name AS product_name, r.user_id, r.username, "
                        + "r.rating, r.content, r.create_time "
                        + "FROM t_review r LEFT JOIN t_product p ON p.id = r.product_id "
                        + "WHERE r.product_id = ? ORDER BY r.create_time DESC, r.id DESC LIMIT ? OFFSET ?",
                this::mapReview, productId, safeSize, (safePage - 1) * safeSize);
        double avgRating = avg == null ? 0 : Math.round(avg * 10) / 10.0;
        return new ReviewPageResponse(total == null ? 0 : total, records, avgRating);
    }

    /** 发表评价（登录后），商品必须存在且上架。 */
    @Transactional(rollbackFor = Exception.class)
    public ReviewResponse createReview(Long productId, Long userId, String username,
                                       ReviewRequest request) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_product WHERE id = ? AND status = 1", Long.class, productId);
        if (count == null || count == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在或已下架: " + productId);
        }
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO t_review (product_id, user_id, username, rating, content) "
                            + "VALUES (?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, productId);
            ps.setLong(2, userId);
            ps.setString(3, username);
            ps.setInt(4, request.rating());
            ps.setString(5, request.content() == null ? "" : request.content().trim());
            return ps;
        }, keyHolder);
        Long id = keyHolder.getKey().longValue();
        log.info("发表评价 id={} productId={} userId={} rating={}", id, productId, userId, request.rating());
        return findReviewById(id);
    }

    /** 后台评价分页，keyword 模糊匹配评价内容/用户名。 */
    public PageResponse<ReviewResponse> pageAdminReviews(int page, int size, String keyword) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (r.content LIKE ? OR r.username LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        String from = " FROM t_review r LEFT JOIN t_product p ON p.id = r.product_id";
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*)" + from + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(safeSize);
        pageArgs.add((safePage - 1) * safeSize);
        List<ReviewResponse> records = jdbcTemplate.query(
                "SELECT r.id, r.product_id, p.name AS product_name, r.user_id, r.username, "
                        + "r.rating, r.content, r.create_time" + from + where
                        + " ORDER BY r.create_time DESC, r.id DESC LIMIT ? OFFSET ?",
                this::mapReview, pageArgs.toArray());
        return new PageResponse<>(total == null ? 0 : total, records);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteReview(Long id) {
        int rows = jdbcTemplate.update("DELETE FROM t_review WHERE id = ?", id);
        if (rows == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "评价不存在: " + id);
        }
        log.info("后台删除评价 id={}", id);
    }

    private ReviewResponse findReviewById(Long id) {
        List<ReviewResponse> list = jdbcTemplate.query(
                "SELECT r.id, r.product_id, p.name AS product_name, r.user_id, r.username, "
                        + "r.rating, r.content, r.create_time "
                        + "FROM t_review r LEFT JOIN t_product p ON p.id = r.product_id WHERE r.id = ?",
                this::mapReview, id);
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "评价不存在: " + id);
        }
        return list.get(0);
    }

    private ReviewResponse mapReview(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        java.sql.Timestamp createTime = rs.getTimestamp("create_time");
        return new ReviewResponse(
                rs.getLong("id"),
                rs.getLong("product_id"),
                rs.getString("product_name"),
                rs.getLong("user_id"),
                rs.getString("username"),
                rs.getInt("rating"),
                rs.getString("content"),
                createTime == null ? null : createTime.toLocalDateTime().format(
                        java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
    }

    // ---------- 内部工具 ----------

    /** 同一商品在 items 里出现多次时先合并数量，避免分两次扣导致判断不准。 */
    private Map<Long, Integer> aggregate(List<StockItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("items 不能为空");
        }
        Map<Long, Integer> merged = new LinkedHashMap<>();
        for (StockItem item : items) {
            merged.merge(item.productId(), item.count(), Integer::sum);
        }
        return merged;
    }

    private ProductResponse findProductById(Long id) {
        List<ProductResponse> list = jdbcTemplate.query(
                "SELECT " + PRODUCT_COLUMNS + PRODUCT_FROM + " WHERE p.id = ?",
                this::mapProduct, id);
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在: " + id);
        }
        return list.get(0);
    }

    private void requireCategoryExists(Long categoryId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_category WHERE id = ?", Long.class, categoryId);
        if (count == null || count == 0) {
            throw new IllegalArgumentException("分类不存在: " + categoryId);
        }
    }

    private void requireFieldsForCreate(ProductRequest request) {
        if (request.categoryId() == null) {
            throw new IllegalArgumentException("categoryId 不能为空");
        }
        if (request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("name 不能为空");
        }
        if (request.price() == null) {
            throw new IllegalArgumentException("price 不能为空");
        }
    }

    private ProductResponse mapProduct(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new ProductResponse(
                rs.getLong("id"),
                rs.getLong("category_id"),
                rs.getString("category_name"),
                rs.getString("name"),
                rs.getString("subtitle"),
                rs.getBigDecimal("price"),
                rs.getInt("stock"),
                rs.getString("image_url"),
                rs.getInt("status"),
                rs.getString("description"),
                rs.getInt("sales"));
    }

    private void deleteProductCache(Long id) {
        redisTemplate.delete(CACHE_KEY_PREFIX + id);
    }

    private void deleteAllProductCaches() {
        // 用 SCAN 而不是 KEYS，避免大 keyspace 时阻塞 Redis
        try (Cursor<String> cursor = redisTemplate.scan(
                ScanOptions.scanOptions().match(CACHE_KEY_PREFIX + "*").count(100).build())) {
            List<String> keys = new ArrayList<>();
            cursor.forEachRemaining(keys::add);
            if (!keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (Exception e) {
            log.warn("清理商品缓存失败", e);
        }
    }

    // ---------- DTO ----------

    public record CategoryResponse(Long id, String name, Integer sort) {
    }

    public record ProductResponse(Long id, Long categoryId, String categoryName,
                                  String name, String subtitle, BigDecimal price,
                                  Integer stock, String imageUrl, Integer status,
                                  String description, Integer sales) {
    }

    public record PageResponse<T>(Long total, List<T> records) {
    }

    public record ProductRequest(
            Long categoryId,
            @Size(max = 128, message = "name 最长 128 个字符") String name,
            @Size(max = 255, message = "subtitle 最长 255 个字符") String subtitle,
            @PositiveOrZero(message = "price 不能为负数") BigDecimal price,
            @PositiveOrZero(message = "stock 不能为负数") Integer stock,
            @Size(max = 512, message = "imageUrl 最长 512 个字符") String imageUrl,
            @Min(value = 0, message = "status 只能是 0 或 1")
            @jakarta.validation.constraints.Max(value = 1, message = "status 只能是 0 或 1") Integer status,
            @Size(max = 5000, message = "description 最长 5000 个字符") String description) {
    }

    public record CategoryRequest(
            @NotBlank(message = "name 不能为空")
            @Size(max = 64, message = "name 最长 64 个字符") String name,
            Integer sort) {
    }

    public record StockItem(
            @NotNull(message = "productId 不能为空") Long productId,
            @NotNull(message = "count 不能为空")
            @Min(value = 1, message = "count 必须大于 0") Integer count) {
    }

    public record BatchProductResponse(Long id, String name, BigDecimal price,
                                       Integer stock, String imageUrl, Integer status,
                                       Long categoryId, String categoryName) {
    }

    public record ReviewRequest(
            @NotNull(message = "rating 不能为空")
            @Min(value = 1, message = "rating 须为 1-5")
            @jakarta.validation.constraints.Max(value = 5, message = "rating 须为 1-5") Integer rating,
            @Size(max = 500, message = "content 最长 500 个字符") String content) {
    }

    public record ReviewResponse(Long id, Long productId, String productName, Long userId,
                                 String username, Integer rating, String content, String createTime) {
    }

    public record ReviewPageResponse(Long total, List<ReviewResponse> records, Double avgRating) {
    }
}
