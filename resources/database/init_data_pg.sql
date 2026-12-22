-- 初始化用户数据
-- password 为加盐 MD5 密文，加密规则见 AuthServiceImpl#slatPassword：md5("lingshu" + password)
-- admin 密码为 admin
INSERT INTO "t_user" (id, username, password, role, avatar, create_time, update_time)
VALUES
    ('1000000000000000001', 'admin', '2c659739b0795f057de8628789f82b4a', 'admin', 'https://static.deepseek.com/user-avatar/yoQyEO7rbu11QYvFMDP-oJjt', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- 初始化术语归一化字典数据
-- 语义方向：source 为用户输入中可能出现的原始词（缩写/同义词/口语），standard_term 为归一化后的标准术语
INSERT INTO "t_term_dict" (id, standard_term, source, priority, status, create_time, update_time)
VALUES
    ('2000000000000000001', '检索增强生成', 'RAG',   10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000002', '检索增强生成', 'rag技术', 5, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000003', '大语言模型',   'LLM',   10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000004', '大语言模型',   '大模型',  5, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000005', '知识库',      'KB',    10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000006', '向量嵌入',    'Embedding', 10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000007', '向量嵌入',    '向量化',  5, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000008', '文档分块',    'chunk', 10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000009', '文档分块',    '切块',   5, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000010', '提示词',      'Prompt', 10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000011', '智能体',      'Agent', 10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000012', '模型幻觉',    '幻觉',   5, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000013', '相似度检索',  '召回',   5, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000014', '相似度检索',  '向量检索', 5, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('2000000000000000015', '文档总结',    '内容摘要', 5, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
