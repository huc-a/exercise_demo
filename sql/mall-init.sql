-- 商城 mall-demo 初始化脚本（幂等，可重复执行）
-- 前提：exercise-demo 的 MySQL 已启动。导入方式（在 exercise-demo 目录或任意能连 MySQL 的地方）：
--   docker exec -i exercise-mysql mysql --default-character-set=utf8mb4 -uroot -p<密码> < sql/mall-init.sql
-- 三个业务库各有一张 Seata AT 模式的 undo_log 表（存回滚信息，Seata 客户端自动读写，不要手动改）。

SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS `mall_user_db`    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS `mall_product_db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS `mall_order_db`   DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- ============ mall_user_db ============
USE `mall_user_db`;

CREATE TABLE IF NOT EXISTS `t_user` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `username`    VARCHAR(64)  NOT NULL COMMENT '用户名（唯一）',
  `password`    VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希后的密码',
  `nickname`    VARCHAR(64)  DEFAULT NULL COMMENT '昵称',
  `role`        VARCHAR(16)  NOT NULL DEFAULT 'USER' COMMENT '角色：USER=普通用户，ADMIN=管理员',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS `undo_log` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `branch_id`     BIGINT       NOT NULL COMMENT '分支事务ID',
  `xid`           VARCHAR(128) NOT NULL COMMENT '全局事务ID',
  `context`       VARCHAR(128) NOT NULL COMMENT 'undo_log上下文，如序列化方式',
  `rollback_info` LONGBLOB     NOT NULL COMMENT '回滚信息',
  `log_status`    INT          NOT NULL COMMENT '0=正常，1=防悬挂',
  `log_created`   DATETIME(6)  NOT NULL COMMENT '创建时间',
  `log_modified`  DATETIME(6)  NOT NULL COMMENT '修改时间',
  `ext`           VARCHAR(100) DEFAULT NULL COMMENT '扩展字段',
  PRIMARY KEY (`id`),
  UNIQUE KEY `ux_undo_log` (`xid`, `branch_id`),
  KEY `ix_log_created` (`log_created`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Seata AT undo表';

-- 种子用户：只建管理员 admin（初始密码 admin123，BCrypt 哈希）。
-- 【生产必须】首次登录后立即修改管理员密码；演示用户 demo 已移除，生产不要建演示账号，
-- 普通用户走前台注册接口创建。
-- 重复导入时不覆盖 password，避免把已修改的管理员密码重置回初始值。
INSERT INTO `t_user` (`id`, `username`, `password`, `nickname`, `role`) VALUES
  (1, 'admin', '$2b$10$jkzqmnM.CkQyt6P1Vr2e6.FaC9MSDxYZRe1aj0DwfpyvHkXF8pHQC', '管理员', 'ADMIN')
ON DUPLICATE KEY UPDATE `nickname` = VALUES(`nickname`), `role` = VALUES(`role`);

-- ============ mall_product_db ============
USE `mall_product_db`;

CREATE TABLE IF NOT EXISTS `t_category` (
  `id`   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  `name` VARCHAR(64)  NOT NULL COMMENT '分类名称',
  `sort` INT          NOT NULL DEFAULT 0 COMMENT '排序，越小越靠前',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表';

CREATE TABLE IF NOT EXISTS `t_product` (
  `id`          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '商品ID',
  `category_id` BIGINT        NOT NULL COMMENT '分类ID',
  `name`        VARCHAR(128)  NOT NULL COMMENT '商品名称',
  `subtitle`    VARCHAR(255)  DEFAULT NULL COMMENT '副标题/卖点',
  `price`       DECIMAL(12,2) NOT NULL COMMENT '单价',
  `stock`       INT           NOT NULL DEFAULT 0 COMMENT '库存',
  `image_url`   VARCHAR(512)  DEFAULT NULL COMMENT '商品图片地址',
  `status`      TINYINT       NOT NULL DEFAULT 1 COMMENT '状态：1=上架，0=下架',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_category` (`category_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

CREATE TABLE IF NOT EXISTS `undo_log` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `branch_id`     BIGINT       NOT NULL COMMENT '分支事务ID',
  `xid`           VARCHAR(128) NOT NULL COMMENT '全局事务ID',
  `context`       VARCHAR(128) NOT NULL COMMENT 'undo_log上下文，如序列化方式',
  `rollback_info` LONGBLOB     NOT NULL COMMENT '回滚信息',
  `log_status`    INT          NOT NULL COMMENT '0=正常，1=防悬挂',
  `log_created`   DATETIME(6)  NOT NULL COMMENT '创建时间',
  `log_modified`  DATETIME(6)  NOT NULL COMMENT '修改时间',
  `ext`           VARCHAR(100) DEFAULT NULL COMMENT '扩展字段',
  PRIMARY KEY (`id`),
  UNIQUE KEY `ux_undo_log` (`xid`, `branch_id`),
  KEY `ix_log_created` (`log_created`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Seata AT undo表';

-- 种子分类
INSERT INTO `t_category` (`id`, `name`, `sort`) VALUES
  (1, '手机数码', 1),
  (2, '家用电器', 2),
  (3, '服饰鞋包', 3),
  (4, '食品生鲜', 4)
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `sort` = VALUES(`sort`);

-- 种子商品（基础8个；文末毕设扩充段扩到8分类32商品并补描述/销量）
INSERT INTO `t_product` (`id`, `category_id`, `name`, `subtitle`, `price`, `stock`, `image_url`, `status`) VALUES
  (1, 1, '智能手机 X1',   '6.7英寸高刷屏，5G双卡',     2999.00, 100, 'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80', 1),
  (2, 1, '无线蓝牙耳机',   '主动降噪，续航30小时',       399.00, 200, 'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80', 1),
  (3, 2, '变频空调 1.5匹', '一级能效，冷暖两用',        2499.00,  50, '/products/aircon.webp', 1),
  (4, 2, '扫地机器人',     '激光导航，自动回充',        1299.00,  80, 'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80', 1),
  (5, 3, '休闲运动鞋',     '透气网面，轻便缓震',         459.00, 150, 'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80', 1),
  (6, 3, '双肩背包',       '大容量，防泼水面料',         259.00, 120, 'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80', 1),
  (7, 4, '坚果礼盒',       '每日坚果，独立小包装',       129.00, 300, 'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80', 1),
  (8, 4, '有机大米 5kg',   '当季新米，真空包装',          69.90, 500, 'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80', 1)
ON DUPLICATE KEY UPDATE `category_id` = VALUES(`category_id`), `name` = VALUES(`name`),
  `subtitle` = VALUES(`subtitle`), `image_url` = VALUES(`image_url`);

-- ============ mall_order_db ============
USE `mall_order_db`;

CREATE TABLE IF NOT EXISTS `t_order` (
  `id`               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '订单ID',
  `order_no`         VARCHAR(32)   NOT NULL COMMENT '订单号（唯一）',
  `user_id`          BIGINT        NOT NULL COMMENT '下单用户ID',
  `total_amount`     DECIMAL(12,2) NOT NULL COMMENT '订单总金额',
  `status`           VARCHAR(16)   NOT NULL DEFAULT 'UNPAID' COMMENT '状态：UNPAID=待支付，PAID=已支付，SHIPPED=已发货，CANCELLED=已取消',
  `receiver_name`    VARCHAR(64)   NOT NULL COMMENT '收货人',
  `receiver_phone`   VARCHAR(32)   NOT NULL COMMENT '收货人电话',
  `receiver_address` VARCHAR(255)  NOT NULL COMMENT '收货地址',
  `create_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `pay_time`         DATETIME      DEFAULT NULL COMMENT '支付时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

CREATE TABLE IF NOT EXISTS `t_order_item` (
  `id`           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '明细ID',
  `order_id`     BIGINT        NOT NULL COMMENT '订单ID',
  `product_id`   BIGINT        NOT NULL COMMENT '商品ID',
  `product_name` VARCHAR(128)  NOT NULL COMMENT '下单时商品名称（快照）',
  `price`        DECIMAL(12,2) NOT NULL COMMENT '下单时单价（快照）',
  `count`        INT           NOT NULL COMMENT '购买数量',
  `image_url`    VARCHAR(512)  DEFAULT NULL COMMENT '下单时商品图片（快照）',
  PRIMARY KEY (`id`),
  KEY `idx_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单明细表';

CREATE TABLE IF NOT EXISTS `undo_log` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `branch_id`     BIGINT       NOT NULL COMMENT '分支事务ID',
  `xid`           VARCHAR(128) NOT NULL COMMENT '全局事务ID',
  `context`       VARCHAR(128) NOT NULL COMMENT 'undo_log上下文，如序列化方式',
  `rollback_info` LONGBLOB     NOT NULL COMMENT '回滚信息',
  `log_status`    INT          NOT NULL COMMENT '0=正常，1=防悬挂',
  `log_created`   DATETIME(6)  NOT NULL COMMENT '创建时间',
  `log_modified`  DATETIME(6)  NOT NULL COMMENT '修改时间',
  `ext`           VARCHAR(100) DEFAULT NULL COMMENT '扩展字段',
  PRIMARY KEY (`id`),
  UNIQUE KEY `ux_undo_log` (`xid`, `branch_id`),
  KEY `ix_log_created` (`log_created`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Seata AT undo表';

-- ============ 毕设扩充：新表/新列/种子数据（upgrade 与 init 共用此段） ============
-- 图片说明：新商品图片复用已实测可访问的 Unsplash 品类图（手机/耳机/空调/扫地机/鞋/包/坚果/大米），
-- 按品类接近分配，避免编造不存在的 photo id 导致破图；正式运营应替换为商品实拍图。

-- ---------- 幂等加列（存储过程判断 information_schema） ----------
USE `mall_user_db`;
DROP PROCEDURE IF EXISTS mall_add_column;
DELIMITER $$
CREATE PROCEDURE mall_add_column(IN p_db VARCHAR(64), IN p_table VARCHAR(64), IN p_col VARCHAR(64), IN p_def VARCHAR(255))
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = p_db AND TABLE_NAME = p_table AND COLUMN_NAME = p_col) THEN
    SET @sql = CONCAT('ALTER TABLE `', p_db, '`.`', p_table, '` ADD COLUMN `', p_col, '` ', p_def);
    PREPARE stmt FROM @sql;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
  END IF;
END$$
DELIMITER ;
CALL mall_add_column('mall_user_db','t_user','status','TINYINT NOT NULL DEFAULT 1 COMMENT ''状态：1=正常，0=禁用''');
CALL mall_add_column('mall_product_db','t_product','description','TEXT DEFAULT NULL COMMENT ''商品详情描述''');
CALL mall_add_column('mall_product_db','t_product','sales','INT NOT NULL DEFAULT 0 COMMENT ''累计销量''');
CALL mall_add_column('mall_order_db','t_order','discount_amount','DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT ''优惠金额''');
CALL mall_add_column('mall_order_db','t_order','user_coupon_id','BIGINT DEFAULT NULL COMMENT ''使用的用户优惠券ID''');
CALL mall_add_column('mall_order_db','t_order','refund_reason','VARCHAR(255) DEFAULT NULL COMMENT ''退款原因''');
DROP PROCEDURE IF EXISTS mall_add_column;

-- ---------- 新表 ----------
CREATE TABLE IF NOT EXISTS `mall_user_db`.`t_address` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '地址ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `receiver_name` VARCHAR(64) NOT NULL COMMENT '收货人',
  `receiver_phone` VARCHAR(32) NOT NULL COMMENT '收货人电话',
  `province` VARCHAR(64) NOT NULL COMMENT '省',
  `city` VARCHAR(64) NOT NULL COMMENT '市',
  `district` VARCHAR(64) NOT NULL COMMENT '区/县',
  `detail` VARCHAR(255) NOT NULL COMMENT '详细地址',
  `is_default` TINYINT NOT NULL DEFAULT 0 COMMENT '是否默认地址：1=是，0=否',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`), KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收货地址表';

CREATE TABLE IF NOT EXISTS `mall_product_db`.`t_favorite` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '收藏ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `product_id` BIGINT NOT NULL COMMENT '商品ID',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`), UNIQUE KEY `uk_user_product` (`user_id`,`product_id`), KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品收藏表';

CREATE TABLE IF NOT EXISTS `mall_product_db`.`t_review` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '评价ID',
  `product_id` BIGINT NOT NULL COMMENT '商品ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `username` VARCHAR(64) NOT NULL COMMENT '评价人昵称快照',
  `rating` TINYINT NOT NULL COMMENT '评分1-5',
  `content` VARCHAR(500) NOT NULL COMMENT '评价内容',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评价时间',
  PRIMARY KEY (`id`), KEY `idx_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品评价表';

CREATE TABLE IF NOT EXISTS `mall_order_db`.`t_coupon` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '优惠券ID',
  `name` VARCHAR(128) NOT NULL COMMENT '券名称',
  `type` VARCHAR(32) NOT NULL COMMENT '类型：FULL_REDUCTION=满减，DISCOUNT=折扣',
  `threshold` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '使用门槛金额',
  `discount_value` DECIMAL(10,2) NOT NULL COMMENT '满减金额或折扣率（如0.90）',
  `total_count` INT NOT NULL DEFAULT 0 COMMENT '发行总量',
  `claimed_count` INT NOT NULL DEFAULT 0 COMMENT '已领取数量',
  `start_time` DATETIME NOT NULL COMMENT '生效时间',
  `end_time` DATETIME NOT NULL COMMENT '失效时间',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=启用，0=停用',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券表';

CREATE TABLE IF NOT EXISTS `mall_order_db`.`t_user_coupon` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户券ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `coupon_id` BIGINT NOT NULL COMMENT '优惠券ID',
  `status` VARCHAR(16) NOT NULL DEFAULT 'UNUSED' COMMENT '状态：UNUSED=未使用，USED=已使用，EXPIRED=已过期',
  `claim_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '领取时间',
  `use_time` DATETIME DEFAULT NULL COMMENT '使用时间',
  `order_id` BIGINT DEFAULT NULL COMMENT '使用订单ID',
  PRIMARY KEY (`id`), KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户优惠券表';

-- ---------- 种子：分类扩到8个 ----------
INSERT INTO `mall_product_db`.`t_category` (`id`,`name`,`sort`) VALUES
  (5,'图书音像',5),(6,'运动户外',6),(7,'美妆个护',7),(8,'家居生活',8)
ON DUPLICATE KEY UPDATE `name`=VALUES(`name`),`sort`=VALUES(`sort`);

-- ---------- 种子：6个普通用户（密码统一 Test12345，BCrypt哈希已验证匹配明文） ----------
-- id用101-106避免与前台注册用户id冲突；重复执行不覆盖密码/状态。
INSERT INTO `mall_user_db`.`t_user` (`id`,`username`,`password`,`nickname`,`role`,`status`) VALUES
  (101,'zhangsan','$2b$10$81vgYz7YRCsxlZ0Eros8QeF3PuZzw1w1jJm8MKs6GyeKwsUe35ATm','张三','USER',1),
  (102,'lisi','$2b$10$81vgYz7YRCsxlZ0Eros8QeF3PuZzw1w1jJm8MKs6GyeKwsUe35ATm','李四','USER',1),
  (103,'wangwu','$2b$10$81vgYz7YRCsxlZ0Eros8QeF3PuZzw1w1jJm8MKs6GyeKwsUe35ATm','王五','USER',1),
  (104,'zhaoliu','$2b$10$81vgYz7YRCsxlZ0Eros8QeF3PuZzw1w1jJm8MKs6GyeKwsUe35ATm','赵六','USER',1),
  (105,'qianqi','$2b$10$81vgYz7YRCsxlZ0Eros8QeF3PuZzw1w1jJm8MKs6GyeKwsUe35ATm','钱七','USER',1),
  (106,'sunba','$2b$10$81vgYz7YRCsxlZ0Eros8QeF3PuZzw1w1jJm8MKs6GyeKwsUe35ATm','孙八','USER',1)
ON DUPLICATE KEY UPDATE `nickname`=VALUES(`nickname`);

-- ---------- 种子：商品扩到32个（每分类4个） ----------
-- 重复执行只更新名称/副标题/描述/图片/分类，不覆盖价格/库存/销量/状态，避免冲掉运营数据。
INSERT INTO `mall_product_db`.`t_product` (`id`,`category_id`,`name`,`subtitle`,`description`,`price`,`stock`,`sales`,`image_url`,`status`) VALUES
  (1,1,'智能手机 X1','6.7英寸高刷屏，5G双卡','旗舰级处理器，120Hz高刷新率屏幕，5000mAh大电池，支持5G双卡双待与快充，拍照清晰夜景出色。',2999.00,100,856,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80',1),
  (2,1,'无线蓝牙耳机','主动降噪，续航30小时','主动降噪与通透模式，单次续航8小时，配合充电盒总续航30小时，佩戴舒适通话清晰。',399.00,200,1523,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80',1),
  (3,2,'变频空调 1.5匹','一级能效，冷暖两用','一级能效变频压缩机，冷暖两用，智能控温与自清洁，适合15-23平方米房间。',2499.00,50,432,'/products/aircon.webp',1),
  (4,2,'扫地机器人','激光导航，自动回充','激光导航建图规划路径，扫拖一体，大吸力除尘，低电量自动回充续扫。',1299.00,80,678,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80',1),
  (5,3,'休闲运动鞋','透气网面，轻便缓震','透气针织鞋面，轻量缓震中底，日常通勤与慢跑都舒适，防滑耐磨大底。',459.00,150,934,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80',1),
  (6,3,'双肩背包','大容量，防泼水面料','20L大容量多隔层，独立电脑仓，防泼水面料，减压肩带适合通勤旅行。',259.00,120,567,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80',1),
  (7,4,'坚果礼盒','每日坚果，独立小包装','精选巴旦木腰果核桃等混合坚果，独立小包装锁鲜，送礼自食两相宜。',129.00,300,2100,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80',1),
  (8,4,'有机大米 5kg','当季新米，真空包装','当季新米真空包装，米粒饱满饭香浓郁，适合家庭日常主食。',69.90,500,3200,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80',1),
  (9,1,'平板电脑 11英寸','2.5K护眼屏，手写笔支持','11英寸2.5K高清护眼屏，支持手写笔与分屏多任务，学习办公娱乐一机搞定。',2199.00,90,345,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80',1),
  (10,1,'智能手表 S2','心率血氧监测，长续航','全天候心率血氧睡眠监测，百余种运动模式，续航可达14天，5ATM防水。',899.00,160,789,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80',1),
  (11,2,'智能电饭煲 4L','IH加热，预约定时','IH电磁加热受热均匀，4L容量适合3-6人，24小时预约，多种烹饪模式。',399.00,140,1120,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80',1),
  (12,2,'空气炸锅 5L','无油低脂，可视窗口','5L大容量可视窗口，无油低脂更健康，智能菜单一键烹饪，易清洗不粘内胆。',499.00,110,876,'/products/aircon.webp',1),
  (13,3,'轻薄羽绒服','90%白鸭绒，防风保暖','90%白鸭绒填充轻盈保暖，防风面料可收纳设计，秋冬通勤百搭。',699.00,130,654,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80',1),
  (14,3,'直筒牛仔裤','弹力面料，百搭版型','弹力牛仔面料活动自如，直筒版型修饰腿型，四季可穿不易褪色。',199.00,260,1430,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80',1),
  (15,4,'新鲜草莓 1kg','产地直采，顺丰冷链','产地直采大果草莓，冷链配送锁鲜，果香浓郁酸甜多汁。',59.90,400,2876,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80',1),
  (16,4,'特级初榨橄榄油','冷压榨取，1L装','冷压榨取保留营养，适合凉拌与低温烹饪，1L家庭装。',89.00,220,765,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80',1),
  (17,5,'深入理解Java虚拟机','第3版，程序员必读','系统讲解JVM内存管理、垃圾回收与性能调优，Java进阶经典著作。',129.00,180,432,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80',1),
  (18,5,'三体全集','刘慈欣代表作，三册套装','雨果奖获奖作品三册套装，硬科幻巅峰之作，收藏阅读皆宜。',108.00,300,1980,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80',1),
  (19,5,'时间简史','霍金经典，插图版','霍金代表作插图版，通俗讲解宇宙起源与黑洞，科学启蒙必读。',68.00,250,1230,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80',1),
  (20,5,'尤克里里 23寸','桃花芯木，入门套装','桃花芯木琴身音色温暖，23寸适合新手，附调音器琴包全套配件。',299.00,90,345,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80',1),
  (21,6,'加厚瑜伽垫','防滑减震，6mm加厚','6mm加厚减震保护关节，双面防滑纹理，附绑带方便收纳携带。',89.00,350,1678,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80',1),
  (22,6,'登山包 40L','防泼水，背负系统','40L容量科学背负系统分散压力，防泼水面料，徒步登山好伙伴。',399.00,100,456,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80',1),
  (23,6,'碳素羽毛球拍','超轻4U，攻防兼备','全碳素拍框超轻4U，甜区大击球有力，适合进阶球友。',259.00,170,623,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80',1),
  (24,6,'户外冲锋衣','三合一，防风防水','三合一可拆卸内胆，防风防水透气面料，一衣多穿应对多变天气。',599.00,120,534,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80',1),
  (25,7,'丝绒口红','显白提气色，不易沾杯','丝绒哑光质地显白提气色，滋润不拔干，日常通勤百搭色号。',159.00,280,2345,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80',1),
  (26,7,'补水面膜 10片','玻尿酸保湿，敏感肌可用','玻尿酸深层补水，膜布服帖精华充足，敏感肌也可安心使用。',99.00,420,3120,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80',1),
  (27,7,'氨基酸洗发水','温和清洁，控油蓬松','氨基酸表活温和清洁，控油蓬松不假滑，适合油性发质。',79.00,300,1456,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80',1),
  (28,7,'淡香水 50ml','清新花香调，持久留香','清新花香调前调柑橘中调茉莉，留香持久，通勤约会皆宜。',329.00,110,678,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80',1),
  (29,8,'纯棉四件套','新疆长绒棉，亲肤透气','新疆长绒棉亲肤透气，活性印染不易褪色，1.8米床适用。',299.00,160,987,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80',1),
  (30,8,'收纳箱三件套','大容量，可叠加','大容量分类收纳可叠加摆放，透明可视找物方便，衣柜整理神器。',89.00,380,1765,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80',1),
  (31,8,'香薰蜡烛','大豆蜡，助眠香氛','天然大豆蜡燃烧无黑烟，薰衣草助眠香氛，营造居家氛围感。',59.00,260,843,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80',1),
  (32,8,'绿植盆栽','桌面小盆栽，好养易活','桌面小盆栽净化空气好养易活，附陶瓷花盆，办公居家点缀。',39.90,200,654,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80',1)
ON DUPLICATE KEY UPDATE `category_id`=VALUES(`category_id`),`name`=VALUES(`name`),`subtitle`=VALUES(`subtitle`),`description`=VALUES(`description`),`image_url`=VALUES(`image_url`);

-- ---------- 种子：收货地址 ----------
INSERT INTO `mall_user_db`.`t_address` (`id`,`user_id`,`receiver_name`,`receiver_phone`,`province`,`city`,`district`,`detail`,`is_default`) VALUES
  (1,101,'张三','13800001001','广东省','深圳市','南山区','科技园路1号创新大厦1201',1),
  (2,101,'张三','13800001001','广东省','广州市','天河区','珠江新城花城大道88号',0),
  (3,102,'李四','13800001002','北京市','北京市','朝阳区','望京街道阜通东大街6号',1),
  (4,103,'王五','13800001003','上海市','上海市','浦东新区','张江高科技园区碧波路690号',1),
  (5,104,'赵六','13800001004','浙江省','杭州市','西湖区','文三路478号华星时代广场',1),
  (6,105,'钱七','13800001005','四川省','成都市','武侯区','天府大道北段28号',1),
  (7,106,'孙八','13800001006','湖北省','武汉市','洪山区','光谷大道77号金融港',1),
  (8,102,'李四','13800001002','北京市','北京市','海淀区','中关村大街27号',0)
ON DUPLICATE KEY UPDATE `id`=`id`;

-- ---------- 种子：商品收藏 ----------
INSERT INTO `mall_product_db`.`t_favorite` (`id`,`user_id`,`product_id`) VALUES
  (1,101,1),
  (2,101,2),
  (3,101,18),
  (4,102,5),
  (5,102,21),
  (6,103,3),
  (7,103,29),
  (8,104,10),
  (9,104,23),
  (10,105,25),
  (11,105,26),
  (12,106,7),
  (13,106,8),
  (14,101,22),
  (15,103,12)
ON DUPLICATE KEY UPDATE `id`=`id`;

-- ---------- 种子：商品评价40条 ----------
INSERT INTO `mall_product_db`.`t_review` (`id`,`product_id`,`user_id`,`username`,`rating`,`content`,`create_time`) VALUES
  (1,1,102,'李四',4,'物流很快，包装完好，商品和描述一致。','2026-12-24 10:26:00'),
  (2,1,103,'王五',5,'用了几天感觉不错，性价比很高。','2026-12-10 11:50:00'),
  (3,1,104,'赵六',5,'做工精细，细节处理得很好。','2026-12-12 18:26:00'),
  (4,2,105,'钱七',3,'第二次回购了，一如既往的好。','2026-12-01 15:38:00'),
  (5,2,106,'孙八',4,'外观漂亮，功能齐全，满意。','2026-12-03 12:47:00'),
  (6,2,101,'张三',3,'价格实惠，品质超出预期。','2026-12-07 18:22:00'),
  (7,3,102,'李四',5,'客服态度好，商品也没问题。','2026-12-13 20:32:00'),
  (8,3,103,'王五',4,'送给家人的，他们很喜欢。','2026-12-07 16:59:00'),
  (9,3,104,'赵六',5,'整体不错，就是物流慢了一点。','2026-12-19 11:38:00'),
  (10,4,105,'钱七',5,'材质很好，手感舒服，值得入手。','2026-12-19 13:54:00'),
  (11,4,106,'孙八',4,'和图片一样，没有色差，好评。','2026-12-18 17:28:00'),
  (12,4,101,'张三',5,'质量很好，物超所值，推荐购买。','2026-12-01 16:14:00'),
  (13,5,102,'李四',5,'物流很快，包装完好，商品和描述一致。','2026-12-23 14:46:00'),
  (14,5,103,'王五',5,'用了几天感觉不错，性价比很高。','2026-12-08 17:17:00'),
  (15,5,104,'赵六',5,'做工精细，细节处理得很好。','2026-12-24 20:29:00'),
  (16,6,105,'钱七',5,'第二次回购了，一如既往的好。','2026-12-12 21:41:00'),
  (17,6,106,'孙八',5,'外观漂亮，功能齐全，满意。','2026-12-09 11:19:00'),
  (18,6,101,'张三',5,'价格实惠，品质超出预期。','2026-12-23 18:29:00'),
  (19,7,102,'李四',4,'客服态度好，商品也没问题。','2026-12-02 13:38:00'),
  (20,7,103,'王五',4,'送给家人的，他们很喜欢。','2026-12-18 20:57:00'),
  (21,7,104,'赵六',4,'整体不错，就是物流慢了一点。','2026-12-22 21:33:00'),
  (22,8,105,'钱七',5,'材质很好，手感舒服，值得入手。','2026-12-14 13:56:00'),
  (23,8,106,'孙八',5,'和图片一样，没有色差，好评。','2026-12-17 11:54:00'),
  (24,8,101,'张三',4,'质量很好，物超所值，推荐购买。','2026-12-19 20:11:00'),
  (25,10,102,'李四',4,'物流很快，包装完好，商品和描述一致。','2026-12-09 19:17:00'),
  (26,10,103,'王五',3,'用了几天感觉不错，性价比很高。','2026-12-06 17:57:00'),
  (27,13,104,'赵六',4,'做工精细，细节处理得很好。','2026-12-10 13:49:00'),
  (28,13,105,'钱七',4,'第二次回购了，一如既往的好。','2026-12-24 10:35:00'),
  (29,18,106,'孙八',5,'外观漂亮，功能齐全，满意。','2026-12-05 21:15:00'),
  (30,18,101,'张三',3,'价格实惠，品质超出预期。','2026-12-04 20:18:00'),
  (31,21,102,'李四',5,'客服态度好，商品也没问题。','2026-12-17 10:45:00'),
  (32,21,103,'王五',5,'送给家人的，他们很喜欢。','2026-12-24 21:39:00'),
  (33,25,104,'赵六',5,'整体不错，就是物流慢了一点。','2026-12-19 09:51:00'),
  (34,25,105,'钱七',5,'材质很好，手感舒服，值得入手。','2026-12-11 14:30:00'),
  (35,26,106,'孙八',4,'和图片一样，没有色差，好评。','2026-12-20 12:44:00'),
  (36,26,101,'张三',4,'质量很好，物超所值，推荐购买。','2026-12-01 12:49:00'),
  (37,29,102,'李四',4,'物流很快，包装完好，商品和描述一致。','2026-12-13 14:43:00'),
  (38,29,103,'王五',5,'用了几天感觉不错，性价比很高。','2026-12-23 15:24:00'),
  (39,32,104,'赵六',4,'做工精细，细节处理得很好。','2026-12-23 15:23:00'),
  (40,32,105,'钱七',4,'第二次回购了，一如既往的好。','2026-12-19 19:39:00')
ON DUPLICATE KEY UPDATE `id`=`id`;

-- ---------- 种子：优惠券5张 ----------
INSERT INTO `mall_order_db`.`t_coupon` (`id`,`name`,`type`,`threshold`,`discount_value`,`total_count`,`claimed_count`,`start_time`,`end_time`,`status`) VALUES
  (1,'满100减10','FULL_REDUCTION',100.00,10.00,1000,126,'2026-12-01 00:00:00','2027-03-31 23:59:59',1),
  (2,'满300减50','FULL_REDUCTION',300.00,50.00,500,88,'2026-12-01 00:00:00','2027-03-31 23:59:59',1),
  (3,'满1000减150','FULL_REDUCTION',1000.00,150.00,200,35,'2026-12-01 00:00:00','2027-03-31 23:59:59',1),
  (4,'全场9折券','DISCOUNT',0.00,0.90,800,210,'2026-12-01 00:00:00','2027-03-31 23:59:59',1),
  (5,'全场8.5折券','DISCOUNT',500.00,0.85,100,42,'2026-12-01 00:00:00','2027-03-31 23:59:59',1)
ON DUPLICATE KEY UPDATE `name`=VALUES(`name`),`type`=VALUES(`type`),`threshold`=VALUES(`threshold`),`discount_value`=VALUES(`discount_value`),`end_time`=VALUES(`end_time`),`status`=VALUES(`status`);

-- 种子：用户已领取优惠券（部分已使用）
INSERT INTO `mall_order_db`.`t_user_coupon` (`id`,`user_id`,`coupon_id`,`status`,`claim_time`,`use_time`,`order_id`) VALUES
  (1,101,1,'UNUSED','2026-12-20 10:00:00',NULL,NULL),
  (2,101,2,'USED','2026-12-18 09:30:00','2026-12-19 14:20:00',1005),
  (3,102,4,'UNUSED','2026-12-21 11:00:00',NULL,NULL),
  (4,103,1,'UNUSED','2026-12-22 15:00:00',NULL,NULL),
  (5,104,3,'UNUSED','2026-12-20 16:40:00',NULL,NULL),
  (6,105,5,'UNUSED','2026-12-23 09:10:00',NULL,NULL),
  (7,106,2,'UNUSED','2026-12-24 13:25:00',NULL,NULL),
  (8,102,1,'USED','2026-12-15 10:20:00','2026-12-16 20:10:00',1012)
ON DUPLICATE KEY UPDATE `id`=`id`;

-- ---------- 种子：历史订单60单（2026-12-12至12-25，金额与明细一致） ----------
-- id用1001-1060避免与真实订单冲突；重复执行不覆盖已有订单。
INSERT INTO `mall_order_db`.`t_order` (`id`,`order_no`,`user_id`,`total_amount`,`status`,`receiver_name`,`receiver_phone`,`receiver_address`,`create_time`,`pay_time`,`discount_amount`,`user_coupon_id`,`refund_reason`) VALUES
  (1001,'M202612121000',101,757.00,'SHIPPED','张三','13800001001','广东省深圳市南山区科技园路1号创新大厦1201','2026-12-12 21:33:00','2026-12-12 21:33:30',0,NULL,NULL),
  (1002,'M202612131001',102,259.00,'SHIPPED','李四','13800001002','北京市朝阳区望京街道阜通东大街6号','2026-12-13 13:18:00','2026-12-13 13:18:30',0,NULL,NULL),
  (1003,'M202612141002',103,8992.00,'SHIPPED','王五','13800001003','上海市浦东新区张江高科技园区碧波路690号','2026-12-14 19:46:00','2026-12-14 19:46:30',0,NULL,NULL),
  (1004,'M202612151003',104,5198.00,'SHIPPED','赵六','13800001004','浙江省杭州市西湖区文三路478号华星时代广场','2026-12-15 08:34:00','2026-12-15 08:34:30',0,NULL,NULL),
  (1005,'M202612161004',105,1086.60,'SHIPPED','钱七','13800001005','四川省成都市武侯区天府大道北段28号','2026-12-16 16:05:00','2026-12-16 16:05:30',0,NULL,NULL),
  (1006,'M202612171005',106,218.00,'PAID','孙八','13800001006','湖北省武汉市洪山区光谷大道77号金融港','2026-12-17 13:30:00','2026-12-17 13:30:30',0,NULL,NULL),
  (1007,'M202612181006',101,1083.00,'PAID','张三','13800001001','广东省深圳市南山区科技园路1号创新大厦1201','2026-12-18 15:40:00','2026-12-18 15:40:30',0,NULL,NULL),
  (1008,'M202612191007',102,3136.80,'PAID','李四','13800001002','北京市朝阳区望京街道阜通东大街6号','2026-12-19 16:40:00','2026-12-19 16:40:30',0,NULL,NULL),
  (1009,'M202612201008',103,8382.00,'UNPAID','王五','13800001003','上海市浦东新区张江高科技园区碧波路690号','2026-12-20 19:06:00',NULL,0,NULL,NULL),
  (1010,'M202612211009',104,2575.80,'CANCELLED','赵六','13800001004','浙江省杭州市西湖区文三路478号华星时代广场','2026-12-21 14:42:00',NULL,0,NULL,NULL),
  (1011,'M202612221010',105,158.90,'SHIPPED','钱七','13800001005','四川省成都市武侯区天府大道北段28号','2026-12-22 17:03:00','2026-12-22 17:03:30',0,NULL,NULL),
  (1012,'M202612231011',106,1415.00,'SHIPPED','孙八','13800001006','湖北省武汉市洪山区光谷大道77号金融港','2026-12-23 18:58:00','2026-12-23 18:58:30',0,NULL,NULL),
  (1013,'M202612241012',101,564.00,'SHIPPED','张三','13800001001','广东省深圳市南山区科技园路1号创新大厦1201','2026-12-24 10:51:00','2026-12-24 10:51:30',0,NULL,NULL),
  (1014,'M202612251013',102,774.00,'SHIPPED','李四','13800001002','北京市朝阳区望京街道阜通东大街6号','2026-12-25 15:35:00','2026-12-25 15:35:30',0,NULL,NULL),
  (1015,'M202612121014',103,398.00,'SHIPPED','王五','13800001003','上海市浦东新区张江高科技园区碧波路690号','2026-12-12 21:18:00','2026-12-12 21:18:30',0,NULL,NULL),
  (1016,'M202612131015',104,1842.00,'PAID','赵六','13800001004','浙江省杭州市西湖区文三路478号华星时代广场','2026-12-13 22:24:00','2026-12-13 22:24:30',0,NULL,NULL),
  (1017,'M202612141016',105,582.00,'PAID','钱七','13800001005','四川省成都市武侯区天府大道北段28号','2026-12-14 19:05:00','2026-12-14 19:05:30',0,NULL,NULL),
  (1018,'M202612151017',106,654.00,'PAID','孙八','13800001006','湖北省武汉市洪山区光谷大道77号金融港','2026-12-15 17:47:00','2026-12-15 17:47:30',0,NULL,NULL),
  (1019,'M202612161018',101,696.00,'UNPAID','张三','13800001001','广东省深圳市南山区科技园路1号创新大厦1201','2026-12-16 14:30:00',NULL,0,NULL,NULL),
  (1020,'M202612171019',102,258.00,'CANCELLED','李四','13800001002','北京市朝阳区望京街道阜通东大街6号','2026-12-17 09:41:00',NULL,0,NULL,NULL),
  (1021,'M202612181020',103,798.00,'SHIPPED','王五','13800001003','上海市浦东新区张江高科技园区碧波路690号','2026-12-18 14:52:00','2026-12-18 14:52:30',0,NULL,NULL),
  (1022,'M202612191021',104,4415.00,'SHIPPED','赵六','13800001004','浙江省杭州市西湖区文三路478号华星时代广场','2026-12-19 14:27:00','2026-12-19 14:27:30',0,NULL,NULL),
  (1023,'M202612201022',105,299.00,'SHIPPED','钱七','13800001005','四川省成都市武侯区天府大道北段28号','2026-12-20 21:55:00','2026-12-20 21:55:30',0,NULL,NULL),
  (1024,'M202612211023',106,798.00,'SHIPPED','孙八','13800001006','湖北省武汉市洪山区光谷大道77号金融港','2026-12-21 22:42:00','2026-12-21 22:42:30',0,NULL,NULL),
  (1025,'M202612221024',101,833.00,'SHIPPED','张三','13800001001','广东省深圳市南山区科技园路1号创新大厦1201','2026-12-22 13:08:00','2026-12-22 13:08:30',0,NULL,NULL),
  (1026,'M202612231025',102,955.00,'PAID','李四','13800001002','北京市朝阳区望京街道阜通东大街6号','2026-12-23 18:35:00','2026-12-23 18:35:30',0,NULL,NULL),
  (1027,'M202612241026',103,1895.00,'PAID','王五','13800001003','上海市浦东新区张江高科技园区碧波路690号','2026-12-24 21:39:00','2026-12-24 21:39:30',0,NULL,NULL),
  (1028,'M202612251027',104,4398.00,'PAID','赵六','13800001004','浙江省杭州市西湖区文三路478号华星时代广场','2026-12-25 18:24:00','2026-12-25 18:24:30',0,NULL,NULL),
  (1029,'M202612121028',105,5693.00,'UNPAID','钱七','13800001005','四川省成都市武侯区天府大道北段28号','2026-12-12 11:34:00',NULL,0,NULL,NULL),
  (1030,'M202612131029',106,4575.00,'CANCELLED','孙八','13800001006','湖北省武汉市洪山区光谷大道77号金融港','2026-12-13 20:04:00',NULL,0,NULL,NULL),
  (1031,'M202612141030',101,1116.60,'SHIPPED','张三','13800001001','广东省深圳市南山区科技园路1号创新大厦1201','2026-12-14 09:15:00','2026-12-14 09:15:30',0,NULL,NULL),
  (1032,'M202612151031',102,7896.00,'SHIPPED','李四','13800001002','北京市朝阳区望京街道阜通东大街6号','2026-12-15 09:09:00','2026-12-15 09:09:30',0,NULL,NULL),
  (1033,'M202612161032',103,478.00,'SHIPPED','王五','13800001003','上海市浦东新区张江高科技园区碧波路690号','2026-12-16 16:07:00','2026-12-16 16:07:30',0,NULL,NULL),
  (1034,'M202612171033',104,1311.00,'SHIPPED','赵六','13800001004','浙江省杭州市西湖区文三路478号华星时代广场','2026-12-17 18:32:00','2026-12-17 18:32:30',0,NULL,NULL),
  (1035,'M202612181034',105,1364.00,'SHIPPED','钱七','13800001005','四川省成都市武侯区天府大道北段28号','2026-12-18 22:36:00','2026-12-18 22:36:30',0,NULL,NULL),
  (1036,'M202612191035',106,6897.00,'PAID','孙八','13800001006','湖北省武汉市洪山区光谷大道77号金融港','2026-12-19 09:29:00','2026-12-19 09:29:30',0,NULL,NULL),
  (1037,'M202612201036',101,1126.70,'PAID','张三','13800001001','广东省深圳市南山区科技园路1号创新大厦1201','2026-12-20 11:20:00','2026-12-20 11:20:30',0,NULL,NULL),
  (1038,'M202612211037',102,178.00,'PAID','李四','13800001002','北京市朝阳区望京街道阜通东大街6号','2026-12-21 10:09:00','2026-12-21 10:09:30',0,NULL,NULL),
  (1039,'M202612221038',103,129.00,'UNPAID','王五','13800001003','上海市浦东新区张江高科技园区碧波路690号','2026-12-22 15:57:00',NULL,0,NULL,NULL),
  (1040,'M202612231039',104,3994.00,'CANCELLED','赵六','13800001004','浙江省杭州市西湖区文三路478号华星时代广场','2026-12-23 20:25:00',NULL,0,NULL,NULL),
  (1041,'M202612241040',105,2997.00,'SHIPPED','钱七','13800001005','四川省成都市武侯区天府大道北段28号','2026-12-24 12:28:00','2026-12-24 12:28:30',0,NULL,NULL),
  (1042,'M202612251041',106,1655.00,'SHIPPED','孙八','13800001006','湖北省武汉市洪山区光谷大道77号金融港','2026-12-25 13:37:00','2026-12-25 13:37:30',0,NULL,NULL),
  (1043,'M202612121042',101,216.00,'SHIPPED','张三','13800001001','广东省深圳市南山区科技园路1号创新大厦1201','2026-12-12 08:02:00','2026-12-12 08:02:30',0,NULL,NULL),
  (1044,'M202612131043',102,209.70,'SHIPPED','李四','13800001002','北京市朝阳区望京街道阜通东大街6号','2026-12-13 16:10:00','2026-12-13 16:10:30',0,NULL,NULL),
  (1045,'M202612141044',103,1413.00,'SHIPPED','王五','13800001003','上海市浦东新区张江高科技园区碧波路690号','2026-12-14 10:30:00','2026-12-14 10:30:30',0,NULL,NULL),
  (1046,'M202612151045',104,4105.00,'PAID','赵六','13800001004','浙江省杭州市西湖区文三路478号华星时代广场','2026-12-15 15:51:00','2026-12-15 15:51:30',0,NULL,NULL),
  (1047,'M202612161046',105,822.00,'PAID','钱七','13800001005','四川省成都市武侯区天府大道北段28号','2026-12-16 19:38:00','2026-12-16 19:38:30',0,NULL,NULL),
  (1048,'M202612171047',106,2074.00,'PAID','孙八','13800001006','湖北省武汉市洪山区光谷大道77号金融港','2026-12-17 13:31:00','2026-12-17 13:31:30',0,NULL,NULL),
  (1049,'M202612181048',101,3116.80,'UNPAID','张三','13800001001','广东省深圳市南山区科技园路1号创新大厦1201','2026-12-18 08:54:00',NULL,0,NULL,NULL),
  (1050,'M202612191049',102,798.00,'CANCELLED','李四','13800001002','北京市朝阳区望京街道阜通东大街6号','2026-12-19 18:12:00',NULL,0,NULL,NULL),
  (1051,'M202612201050',103,258.00,'SHIPPED','王五','13800001003','上海市浦东新区张江高科技园区碧波路690号','2026-12-20 21:52:00','2026-12-20 21:52:30',0,NULL,NULL),
  (1052,'M202612211051',104,2458.00,'SHIPPED','赵六','13800001004','浙江省杭州市西湖区文三路478号华星时代广场','2026-12-21 14:04:00','2026-12-21 14:04:30',0,NULL,NULL),
  (1053,'M202612221052',105,6755.00,'SHIPPED','钱七','13800001005','四川省成都市武侯区天府大道北段28号','2026-12-22 22:43:00','2026-12-22 22:43:30',0,NULL,NULL),
  (1054,'M202612231053',106,935.80,'SHIPPED','孙八','13800001006','湖北省武汉市洪山区光谷大道77号金融港','2026-12-23 14:34:00','2026-12-23 14:34:30',0,NULL,NULL),
  (1055,'M202612241054',101,2095.00,'SHIPPED','张三','13800001001','广东省深圳市南山区科技园路1号创新大厦1201','2026-12-24 22:11:00','2026-12-24 22:11:30',0,NULL,NULL),
  (1056,'M202612251055',102,2013.00,'PAID','李四','13800001002','北京市朝阳区望京街道阜通东大街6号','2026-12-25 09:59:00','2026-12-25 09:59:30',0,NULL,NULL),
  (1057,'M202612121056',103,267.00,'PAID','王五','13800001003','上海市浦东新区张江高科技园区碧波路690号','2026-12-12 10:22:00','2026-12-12 10:22:30',0,NULL,NULL),
  (1058,'M202612131057',104,1299.00,'PAID','赵六','13800001004','浙江省杭州市西湖区文三路478号华星时代广场','2026-12-13 20:11:00','2026-12-13 20:11:30',0,NULL,NULL),
  (1059,'M202612141058',105,437.00,'UNPAID','钱七','13800001005','四川省成都市武侯区天府大道北段28号','2026-12-14 19:41:00',NULL,0,NULL,NULL),
  (1060,'M202612151059',106,9594.00,'CANCELLED','孙八','13800001006','湖北省武汉市洪山区光谷大道77号金融港','2026-12-15 15:37:00',NULL,0,NULL,NULL)
ON DUPLICATE KEY UPDATE `id`=`id`;

INSERT INTO `mall_order_db`.`t_order_item` (`id`,`order_id`,`product_id`,`product_name`,`price`,`count`,`image_url`) VALUES
  (10001,1001,7,'坚果礼盒',129.00,2,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10002,1001,12,'空气炸锅 5L',499.00,1,'/products/aircon.webp'),
  (10003,1002,6,'双肩背包',259.00,1,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10004,1003,3,'变频空调 1.5匹',2499.00,3,'/products/aircon.webp'),
  (10005,1003,26,'补水面膜 10片',99.00,3,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10006,1003,24,'户外冲锋衣',599.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10007,1004,1,'智能手机 X1',2999.00,1,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10008,1004,9,'平板电脑 11英寸',2199.00,1,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10009,1005,8,'有机大米 5kg',69.90,1,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10010,1005,32,'绿植盆栽',39.90,3,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10011,1005,29,'纯棉四件套',299.00,3,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10012,1006,21,'加厚瑜伽垫',89.00,1,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10013,1006,7,'坚果礼盒',129.00,1,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10014,1007,31,'香薰蜡烛',59.00,3,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10015,1007,2,'无线蓝牙耳机',399.00,2,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10016,1007,18,'三体全集',108.00,1,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10017,1008,8,'有机大米 5kg',69.90,2,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10018,1008,4,'扫地机器人',1299.00,2,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10019,1008,22,'登山包 40L',399.00,1,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10020,1009,9,'平板电脑 11英寸',2199.00,3,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10021,1009,13,'轻薄羽绒服',699.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10022,1009,7,'坚果礼盒',129.00,3,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10023,1010,26,'补水面膜 10片',99.00,3,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10024,1010,32,'绿植盆栽',39.90,2,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10025,1010,9,'平板电脑 11英寸',2199.00,1,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10026,1011,15,'新鲜草莓 1kg',59.90,1,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10027,1011,26,'补水面膜 10片',99.00,1,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10028,1012,11,'智能电饭煲 4L',399.00,2,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10029,1012,5,'休闲运动鞋',459.00,1,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10030,1012,27,'氨基酸洗发水',79.00,2,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10031,1013,31,'香薰蜡烛',59.00,3,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10032,1013,7,'坚果礼盒',129.00,3,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10033,1014,28,'淡香水 50ml',329.00,1,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10034,1014,21,'加厚瑜伽垫',89.00,3,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10035,1014,16,'特级初榨橄榄油',89.00,2,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10036,1015,14,'直筒牛仔裤',199.00,2,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10037,1016,16,'特级初榨橄榄油',89.00,3,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10038,1016,22,'登山包 40L',399.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10039,1016,6,'双肩背包',259.00,3,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10040,1017,17,'深入理解Java虚拟机',129.00,2,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10041,1017,18,'三体全集',108.00,3,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10042,1018,30,'收纳箱三件套',89.00,3,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10043,1018,7,'坚果礼盒',129.00,3,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10044,1019,2,'无线蓝牙耳机',399.00,1,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10045,1019,26,'补水面膜 10片',99.00,3,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10046,1020,17,'深入理解Java虚拟机',129.00,2,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10047,1021,22,'登山包 40L',399.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10048,1022,4,'扫地机器人',1299.00,3,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10049,1022,6,'双肩背包',259.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10050,1023,29,'纯棉四件套',299.00,1,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10051,1024,2,'无线蓝牙耳机',399.00,2,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10052,1025,30,'收纳箱三件套',89.00,1,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10053,1025,25,'丝绒口红',159.00,3,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10054,1025,21,'加厚瑜伽垫',89.00,3,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10055,1026,6,'双肩背包',259.00,3,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10056,1026,16,'特级初榨橄榄油',89.00,2,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10057,1027,12,'空气炸锅 5L',499.00,3,'/products/aircon.webp'),
  (10058,1027,14,'直筒牛仔裤',199.00,2,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10059,1028,9,'平板电脑 11英寸',2199.00,2,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10060,1029,24,'户外冲锋衣',599.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10061,1029,4,'扫地机器人',1299.00,3,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10062,1029,20,'尤克里里 23寸',299.00,2,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10063,1030,9,'平板电脑 11英寸',2199.00,2,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10064,1030,31,'香薰蜡烛',59.00,3,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10065,1031,20,'尤克里里 23寸',299.00,3,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10066,1031,32,'绿植盆栽',39.90,1,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10067,1031,15,'新鲜草莓 1kg',59.90,3,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10068,1032,2,'无线蓝牙耳机',399.00,1,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10069,1032,3,'变频空调 1.5匹',2499.00,3,'/products/aircon.webp'),
  (10070,1033,27,'氨基酸洗发水',79.00,1,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10071,1033,2,'无线蓝牙耳机',399.00,1,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10072,1034,28,'淡香水 50ml',329.00,3,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10073,1034,18,'三体全集',108.00,3,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10074,1035,12,'空气炸锅 5L',499.00,2,'/products/aircon.webp'),
  (10075,1035,7,'坚果礼盒',129.00,1,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10076,1035,27,'氨基酸洗发水',79.00,3,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10077,1036,1,'智能手机 X1',2999.00,2,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10078,1036,10,'智能手表 S2',899.00,1,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10079,1037,8,'有机大米 5kg',69.90,3,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10080,1037,6,'双肩背包',259.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10081,1037,11,'智能电饭煲 4L',399.00,1,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10082,1038,16,'特级初榨橄榄油',89.00,2,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10083,1039,7,'坚果礼盒',129.00,1,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10084,1040,4,'扫地机器人',1299.00,2,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10085,1040,12,'空气炸锅 5L',499.00,2,'/products/aircon.webp'),
  (10086,1040,14,'直筒牛仔裤',199.00,2,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10087,1041,4,'扫地机器人',1299.00,2,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10088,1041,2,'无线蓝牙耳机',399.00,1,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10089,1042,11,'智能电饭煲 4L',399.00,1,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10090,1042,28,'淡香水 50ml',329.00,2,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10091,1042,29,'纯棉四件套',299.00,2,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10092,1043,18,'三体全集',108.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10093,1044,8,'有机大米 5kg',69.90,3,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10094,1045,25,'丝绒口红',159.00,2,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10095,1045,5,'休闲运动鞋',459.00,2,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10096,1045,31,'香薰蜡烛',59.00,3,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10097,1046,9,'平板电脑 11英寸',2199.00,1,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10098,1046,18,'三体全集',108.00,1,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10099,1046,10,'智能手表 S2',899.00,2,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10100,1047,18,'三体全集',108.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10101,1047,25,'丝绒口红',159.00,3,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10102,1047,17,'深入理解Java虚拟机',129.00,1,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10103,1048,14,'直筒牛仔裤',199.00,2,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10104,1048,10,'智能手表 S2',899.00,1,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10105,1048,23,'碳素羽毛球拍',259.00,3,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10106,1049,15,'新鲜草莓 1kg',59.90,2,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10107,1049,22,'登山包 40L',399.00,1,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10108,1049,4,'扫地机器人',1299.00,2,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10109,1050,2,'无线蓝牙耳机',399.00,2,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10110,1051,17,'深入理解Java虚拟机',129.00,2,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10111,1052,23,'碳素羽毛球拍',259.00,1,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10112,1052,9,'平板电脑 11英寸',2199.00,1,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10113,1053,9,'平板电脑 11英寸',2199.00,3,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80'),
  (10114,1053,27,'氨基酸洗发水',79.00,2,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10115,1054,32,'绿植盆栽',39.90,2,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10116,1054,20,'尤克里里 23寸',299.00,2,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10117,1054,7,'坚果礼盒',129.00,2,'https://images.unsplash.com/photo-1508061253366-f7da158b6d46?auto=format&fit=crop&w=800&q=80'),
  (10118,1055,24,'户外冲锋衣',599.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10119,1055,29,'纯棉四件套',299.00,3,'https://images.unsplash.com/photo-1586201375761-83865001e31c?auto=format&fit=crop&w=800&q=80'),
  (10120,1056,18,'三体全集',108.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10121,1056,24,'户外冲锋衣',599.00,3,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10122,1057,21,'加厚瑜伽垫',89.00,3,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10123,1058,4,'扫地机器人',1299.00,1,'https://images.unsplash.com/photo-1558317374-067fb5f30001?auto=format&fit=crop&w=800&q=80'),
  (10124,1059,30,'收纳箱三件套',89.00,2,'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'),
  (10125,1059,23,'碳素羽毛球拍',259.00,1,'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?auto=format&fit=crop&w=800&q=80'),
  (10126,1060,14,'直筒牛仔裤',199.00,3,'https://images.unsplash.com/photo-1542291026-7eec264c27ff?auto=format&fit=crop&w=800&q=80'),
  (10127,1060,1,'智能手机 X1',2999.00,3,'https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=800&q=80')
ON DUPLICATE KEY UPDATE `id`=`id`;
