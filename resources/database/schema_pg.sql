-- 创建数据库
CREATE DATABASE lingshu;

-- 启用 pgvector 扩展（注意：必须连接到 lingshu 库执行，例如：
-- docker exec -it postgres psql -U postgres -d lingshu -f schema_pg.sql
-- 若整份脚本在默认 postgres 库上执行，扩展会装错库）
CREATE EXTENSION IF NOT EXISTS vector;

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

-- 知识库表
CREATE TABLE "t_knowledge_base" (
    id              VARCHAR(32)  PRIMARY KEY,
    name            VARCHAR(128) NOT NULL,
    embedding_model VARCHAR(128) NOT NULL,
    collection_name VARCHAR(128) NOT NULL,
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

-- 文档表
CREATE TABLE "t_document" (
    id                VARCHAR(32)  PRIMARY KEY,
    knowledge_base_id VARCHAR(32)  NOT NULL,
    name              VARCHAR(255) NOT NULL,
    storage_key       VARCHAR(512) NOT NULL,
    file_type         VARCHAR(32),
    file_size         BIGINT,
    chunk_config      JSONB        NOT NULL,
    chunk_count       INT          NOT NULL DEFAULT 0,
    status            VARCHAR(32)  NOT NULL DEFAULT 'pending',
    error_msg         VARCHAR(512),
    create_time       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted           INT          NOT NULL DEFAULT 0
);
COMMENT ON TABLE  "t_document"                  IS '文档表';
COMMENT ON COLUMN "t_document".id               IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "t_document".knowledge_base_id IS '所属知识库ID';
COMMENT ON COLUMN "t_document".name             IS '文件名';
COMMENT ON COLUMN "t_document".storage_key      IS '存储对象 key（对象存储中的唯一标识）';
COMMENT ON COLUMN "t_document".file_type        IS '文件类型(pdf/md/txt/docx/xlsx/csv)';
COMMENT ON COLUMN "t_document".file_size        IS '文件大小（字节）';
COMMENT ON COLUMN "t_document".chunk_config     IS '分块配置 {"chunkSize":块大小,"overlap":重叠度,"tolerance":可容忍倍数}（上传时可覆盖默认值，最大容忍度=chunkSize×tolerance）';
COMMENT ON COLUMN "t_document".chunk_count      IS '分块数量（分块完成后回填）';
COMMENT ON COLUMN "t_document".status           IS '处理状态(pending/processing/completed/failed)';
COMMENT ON COLUMN "t_document".error_msg        IS '失败原因';
COMMENT ON COLUMN "t_document".create_time      IS '创建时间';
COMMENT ON COLUMN "t_document".update_time      IS '更新时间';
COMMENT ON COLUMN "t_document".deleted          IS '删除标志';

CREATE INDEX "idx_document_kb_id" ON "t_document" ("knowledge_base_id");

-- 文档分块表
CREATE TABLE "t_document_chunk" (
    id                VARCHAR(32) PRIMARY KEY,
    document_id       VARCHAR(32) NOT NULL,
    knowledge_base_id VARCHAR(32) NOT NULL,
    chunk_index       INT         NOT NULL,
    content           TEXT        NOT NULL,
    embedding_text    TEXT,
    token_count       INT,
    create_time       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted           INT         NOT NULL DEFAULT 0
);
COMMENT ON TABLE  "t_document_chunk"                  IS '文档分块表';
COMMENT ON COLUMN "t_document_chunk".id               IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "t_document_chunk".document_id      IS '所属文档ID';
COMMENT ON COLUMN "t_document_chunk".knowledge_base_id IS '冗余知识库ID（检索/清理免join）';
COMMENT ON COLUMN "t_document_chunk".chunk_index      IS '块在文档内的序号（从0开始，保序）';
COMMENT ON COLUMN "t_document_chunk".content          IS '块文本（文档原貌展示文本）';
COMMENT ON COLUMN "t_document_chunk".embedding_text   IS '向量文本（章节前缀+检索正文，与展示文本不同，重建向量取此列）';
COMMENT ON COLUMN "t_document_chunk".token_count      IS '块token数';
COMMENT ON COLUMN "t_document_chunk".create_time      IS '创建时间';
COMMENT ON COLUMN "t_document_chunk".deleted          IS '删除标志';

CREATE INDEX "idx_chunk_doc_id" ON "t_document_chunk" ("document_id");
CREATE INDEX "idx_chunk_kb_id" ON "t_document_chunk" ("knowledge_base_id");

-- 向量表
CREATE TABLE "t_vector" (
    chunk_id          VARCHAR(32)   PRIMARY KEY,
    knowledge_base_id VARCHAR(32)   NOT NULL,
    embedding         vector(1024)  NOT NULL
);
COMMENT ON TABLE  "t_vector"                  IS '向量表';
COMMENT ON COLUMN "t_vector".chunk_id         IS '分块ID（对应t_document_chunk.id，一对一）';
COMMENT ON COLUMN "t_vector".knowledge_base_id IS '冗余知识库ID（向量检索按库过滤）';
COMMENT ON COLUMN "t_vector".embedding        IS '向量（全局统一维度1024，候选模型需支持dimensions参数）';

CREATE INDEX "idx_vector_kb_id" ON "t_vector" ("knowledge_base_id");
CREATE INDEX "idx_vector_hnsw" ON "t_vector" USING hnsw ("embedding" vector_cosine_ops);

-- 术语归一化字典表

CREATE TABLE "t_term_dict" (
    id            VARCHAR(32)  PRIMARY KEY,
    standard_term VARCHAR(128) NOT NULL,
    source        VARCHAR(128) NOT NULL,
    priority      INT          NOT NULL DEFAULT 0,
    status        INT          NOT NULL DEFAULT 1,
    create_time   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          NOT NULL DEFAULT 0
);
COMMENT ON TABLE  "t_term_dict"               IS '术语归一化字典表（查询改写：source词命中后归一化为standard_term）';
COMMENT ON COLUMN "t_term_dict".id            IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "t_term_dict".standard_term IS '标准术语（归一化后的目标词）';
COMMENT ON COLUMN "t_term_dict".source        IS '来源词（用户输入中出现的原始词/同义词/缩写/黑话）';
COMMENT ON COLUMN "t_term_dict".priority      IS '匹配优先级（同一source命中多条时按此字段取舍，越大越优先）';
COMMENT ON COLUMN "t_term_dict".status        IS '状态(1启用/0停用，停用不参与改写)';
COMMENT ON COLUMN "t_term_dict".create_time   IS '创建时间';
COMMENT ON COLUMN "t_term_dict".update_time   IS '更新时间';
COMMENT ON COLUMN "t_term_dict".deleted       IS '删除标志';

-- 同一来源词仅允许一条映射记录
CREATE UNIQUE INDEX "uk_term_dict_source" ON "t_term_dict" ("source");
CREATE INDEX "idx_term_dict_standard_term" ON "t_term_dict" ("standard_term");

-- 意图树节点配置表
CREATE TABLE "t_intent_node" (
    id           VARCHAR(32)  PRIMARY KEY,
    intent_code  VARCHAR(64)  NOT NULL,
    kind         SMALLINT     NOT NULL DEFAULT 0,
    name         VARCHAR(64)  NOT NULL,
    level        INT          NOT NULL DEFAULT 1,
    parent_code  VARCHAR(64),
    description  VARCHAR(512),
    examples     TEXT,
    sort_order   INT          NOT NULL DEFAULT 0,
    enabled      INT          NOT NULL DEFAULT 1,
    create_time  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted      INT          NOT NULL DEFAULT 0
);
COMMENT ON TABLE  "t_intent_node"              IS '意图树节点配置表（意图识别阶段：树结构+识别素材，供LLM分类）';
COMMENT ON COLUMN "t_intent_node".id           IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "t_intent_node".intent_code  IS '意图唯一标识（父子关联与识别结果均用它表达，如 kb_qa/chitchat）';
COMMENT ON COLUMN "t_intent_node".kind         IS '意图类型（0-系统意图/1-知识库意图）';
COMMENT ON COLUMN "t_intent_node".name         IS '意图展示名称';
COMMENT ON COLUMN "t_intent_node".level        IS '层级（1为根节点，向下递增）';
COMMENT ON COLUMN "t_intent_node".parent_code  IS '父节点intent_code（根节点为NULL）';
COMMENT ON COLUMN "t_intent_node".description  IS '意图语义描述（LLM分类时的判断依据）';
COMMENT ON COLUMN "t_intent_node".examples     IS '示例问题（JSON数组字符串，LLM分类的few-shot素材）';
COMMENT ON COLUMN "t_intent_node".sort_order   IS '同级排序（越小越靠前）';
COMMENT ON COLUMN "t_intent_node".enabled      IS '是否启用(1启用/0停用，停用不参与意图识别)';
COMMENT ON COLUMN "t_intent_node".create_time  IS '创建时间';
COMMENT ON COLUMN "t_intent_node".update_time  IS '更新时间';
COMMENT ON COLUMN "t_intent_node".deleted      IS '删除标志';

-- 意图唯一标识不可重复（软删除后允许复用）
CREATE UNIQUE INDEX "uk_intent_node_code" ON "t_intent_node" ("intent_code") WHERE deleted = 0;

-- 智能体提示词表
CREATE TABLE "t_agent_prompt" (
    id           VARCHAR(32)  PRIMARY KEY,
    kind         SMALLINT     NOT NULL DEFAULT 0,
    name         VARCHAR(64)  NOT NULL,
    content      TEXT         NOT NULL,
    create_time  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted      INT          NOT NULL DEFAULT 0
);
COMMENT ON TABLE  "t_agent_prompt"             IS '智能体提示词表（各类型智能体的提示词配置）';
COMMENT ON COLUMN "t_agent_prompt".id          IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "t_agent_prompt".kind        IS '智能体类型（0-系统内置智能体/1-知识库智能体，可按需扩展其他类型）';
COMMENT ON COLUMN "t_agent_prompt".name        IS '智能体提示词名称';
COMMENT ON COLUMN "t_agent_prompt".content     IS '提示词正文';
COMMENT ON COLUMN "t_agent_prompt".create_time IS '创建时间';
COMMENT ON COLUMN "t_agent_prompt".update_time IS '更新时间';
COMMENT ON COLUMN "t_agent_prompt".deleted     IS '删除标志';