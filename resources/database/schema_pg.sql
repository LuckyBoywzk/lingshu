-- 创建数据库
CREATE DATABASE lingshu;

-- 用户表
CREATE TABLE "t_user" (
    id          VARCHAR(32) PRIMARY KEY,
    username    VARCHAR(64)  NOT NULL UNIQUE,
    password    VARCHAR(128) NOT NULL,
    role        VARCHAR(32)  NOT NULL DEFAULT 'user',
    avatar      VARCHAR(255),
    create_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted     INT          NOT NULL DEFAULT 0
);
COMMENT ON TABLE  "t_user"             IS '用户表';
COMMENT ON COLUMN "t_user".id          IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "t_user".username    IS '用户名';
COMMENT ON COLUMN "t_user".password    IS '密码（加密存储）';
COMMENT ON COLUMN "t_user".role        IS '角色(role/admin)';
COMMENT ON COLUMN "t_user".avatar      IS '头像';
COMMENT ON COLUMN "t_user".create_time IS '创建时间';
COMMENT ON COLUMN "t_user".update_time IS '更新时间';
COMMENT ON COLUMN "t_user".deleted     IS '删除标志';
