-- 建库：中间件库 nacos/seata + 三个业务库（每个业务服务一个库）
-- 本目录脚本只在 MySQL 数据卷为空的首次启动时按文件名字母顺序执行。
CREATE DATABASE IF NOT EXISTS `nacos` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS `seata` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS `order_db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS `inventory_db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS `account_db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
