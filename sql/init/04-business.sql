-- 业务表 + 种子数据
-- 三个业务库各有一张 Seata AT 模式的 undo_log 表（存回滚信息，Seata 客户端自动读写，不要手动改）。

-- ============ order_db ============
USE `order_db`;

CREATE TABLE IF NOT EXISTS `t_order` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '订单ID',
  `user_id`     BIGINT       NOT NULL COMMENT '用户ID',
  `product_id`  BIGINT       NOT NULL COMMENT '商品ID',
  `count`       INT          NOT NULL COMMENT '购买数量',
  `money`       DECIMAL(12,2) NOT NULL COMMENT '订单金额',
  `status`      VARCHAR(16)  NOT NULL DEFAULT 'CREATED' COMMENT '状态：CREATED=已创建，PAID=已支付',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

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

-- ============ inventory_db ============
USE `inventory_db`;

CREATE TABLE IF NOT EXISTS `t_product` (
  `id`    BIGINT        NOT NULL AUTO_INCREMENT COMMENT '商品ID',
  `name`  VARCHAR(128)  NOT NULL COMMENT '商品名称',
  `price` DECIMAL(12,2) NOT NULL COMMENT '单价',
  `stock` INT           NOT NULL DEFAULT 0 COMMENT '库存',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品/库存表';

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

-- 种子商品：商品2 库存只有 5，用于演示库存不足
INSERT INTO `t_product` (`id`, `name`, `price`, `stock`) VALUES
  (1, '练习商品A', 100.00, 100),
  (2, '练习商品B', 50.00, 5)
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `price` = VALUES(`price`), `stock` = VALUES(`stock`);

-- ============ account_db ============
USE `account_db`;

CREATE TABLE IF NOT EXISTS `t_account` (
  `user_id` BIGINT        NOT NULL COMMENT '用户ID',
  `money`   DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '余额',
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='账户表';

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

-- 种子账户：用户2 余额只有 10.00，买 100.00 的商品A 会余额不足，用于演示分布式事务回滚
INSERT INTO `t_account` (`user_id`, `money`) VALUES
  (1, 1000.00),
  (2, 10.00)
ON DUPLICATE KEY UPDATE `money` = VALUES(`money`);
