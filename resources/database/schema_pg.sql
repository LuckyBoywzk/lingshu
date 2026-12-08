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

-- 知识库表
CREATE TABLE "t_knowledge_base" (
    id              VARCHAR(32)  PRIMARY KEY,
    name            VARCHAR(128) NOT NULL,
    embedding_model VARCHAR(128) NOT NULL,
    collection_name VARCHAR(128) NOT NULL UNIQUE,
    create_by       VARCHAR(32)  NOT NULL,
    update_by       VARCHAR(32),
    create_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted         INT          NOT NULL DEFAULT 0
);
COMMENT ON TABLE  "t_knowledge_base"                  IS '知识库表';
COMMENT ON COLUMN "t_knowledge_base".id               IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "t_knowledge_base".name             IS '知识库名称';
COMMENT ON COLUMN "t_knowledge_base".embedding_model  IS '嵌入模型标识';
COMMENT ON COLUMN "t_knowledge_base".collection_name  IS 'Collection名称';
COMMENT ON COLUMN "t_knowledge_base".create_by        IS '创建人';
COMMENT ON COLUMN "t_knowledge_base".update_by        IS '更新人';
COMMENT ON COLUMN "t_knowledge_base".create_time      IS '创建时间';
COMMENT ON COLUMN "t_knowledge_base".update_time      IS '更新时间';
COMMENT ON COLUMN "t_knowledge_base".deleted          IS '删除标志';

-- 会话表
CREATE TABLE "t_conversation" (
    id          VARCHAR(32)  PRIMARY KEY,
    user_id     VARCHAR(32)  NOT NULL,
    title       VARCHAR(128),
    status      VARCHAR(32)  NOT NULL DEFAULT 'generating',
    create_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted     INT          NOT NULL DEFAULT 0
);
COMMENT ON TABLE  "t_conversation"             IS '会话表';
COMMENT ON COLUMN "t_conversation".id          IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "t_conversation".user_id     IS '所属用户ID';
COMMENT ON COLUMN "t_conversation".title       IS '会话标题';
COMMENT ON COLUMN "t_conversation".status      IS '会话状态(generating/finished/stopped/failed)';
COMMENT ON COLUMN "t_conversation".create_time IS '创建时间';
COMMENT ON COLUMN "t_conversation".update_time IS '更新时间';
COMMENT ON COLUMN "t_conversation".deleted     IS '删除标志';

-- 消息表
CREATE TABLE "t_message" (
    id                VARCHAR(32) PRIMARY KEY,
    conversation_id   VARCHAR(32) NOT NULL,
    role              VARCHAR(16) NOT NULL,
    content           TEXT,
    reasoning_content TEXT,
    reasoning_time    INT,
    finish_reason     VARCHAR(32),
    total_tokens      INT,
    create_time       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE  "t_message"                    IS '消息表';
COMMENT ON COLUMN "t_message".id                 IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "t_message".conversation_id    IS '所属会话ID';
COMMENT ON COLUMN "t_message".role               IS '角色(user/assistant)';
COMMENT ON COLUMN "t_message".content            IS '消息正文';
COMMENT ON COLUMN "t_message".reasoning_content  IS '思考内容（仅assistant，开启思考时才有）';
COMMENT ON COLUMN "t_message".reasoning_time     IS '思考耗时秒数（仅assistant，开启思考时才有）';
COMMENT ON COLUMN "t_message".finish_reason      IS '结束原因（仅assistant，stop/length/stopped）';
COMMENT ON COLUMN "t_message".total_tokens       IS 'token总用量（仅assistant）';
COMMENT ON COLUMN "t_message".create_time        IS '创建时间';

CREATE INDEX "idx_message_conversation_id" ON "t_message" ("conversation_id");

-- 消息点赞点踩表
CREATE TABLE "t_message_feedback" (
    id          VARCHAR(32) PRIMARY KEY,
    message_id  VARCHAR(32) NOT NULL,
    user_id     VARCHAR(32) NOT NULL,
    type        INT         NOT NULL,
    create_time TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE  "t_message_feedback"           IS '消息点赞点踩表';
COMMENT ON COLUMN "t_message_feedback".id        IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "t_message_feedback".message_id IS '消息ID';
COMMENT ON COLUMN "t_message_feedback".user_id   IS '操作用户ID';
COMMENT ON COLUMN "t_message_feedback".type      IS '反馈类型(1点赞/-1点踩)';
COMMENT ON COLUMN "t_message_feedback".create_time IS '创建时间';

-- 同一用户对同一消息仅允许一条反馈记录（点赞/点踩互斥，切换时更新）
CREATE UNIQUE INDEX "uk_feedback_message_user" ON "t_message_feedback" ("message_id", "user_id");
CREATE INDEX "idx_feedback_message_id" ON "t_message_feedback" ("message_id");
