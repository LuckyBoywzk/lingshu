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

-- 初始化意图树节点数据
-- 两级树：一级为意图大类（kb_qa 知识库问答 / chitchat 日常闲聊），二级为 kb_qa 下的业务子意图
-- examples 为 JSON 数组字符串，作为意图识别 LLM 分类的 few-shot 素材
INSERT INTO "t_intent_node" (id, intent_code, name, level, parent_code, description, examples, sort_order, enabled, create_time, update_time)
VALUES
    ('3000000000000000001', 'kb_qa', '知识库问答', 1, NULL,
     '用户提出的问题可以在知识库文档中找到答案，或围绕知识库文档内容展开，需要通过检索知识库来回答',
     '["RAG是什么技术？","文档分块的overlap参数有什么作用？","怎么创建一个知识库？"]',
     10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('3000000000000000002', 'rag_tech', 'RAG技术问答', 2, 'kb_qa',
     '关于检索增强生成（RAG）相关技术的提问，涵盖向量嵌入、相似度检索、大语言模型、文档分块、模型幻觉等主题',
     '["向量检索和全文检索的区别是什么？","Embedding模型的dimensions参数是干什么的？","大模型为什么会产生幻觉？"]',
     10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('3000000000000000003', 'product_usage', '产品使用指南', 2, 'kb_qa',
     '关于本知识库产品功能与操作方法的提问，例如知识库管理、文档上传、分块配置、检索问答的使用方式',
     '["上传文档支持哪些格式？","分块大小应该怎么设置？","如何查看文档的分块结果？"]',
     20, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('3000000000000000004', 'chitchat', '日常闲聊', 1, NULL,
     '与知识库内容无关的日常对话，如问候、闲聊、情绪表达等，无需检索知识库，直接由模型自由回答',
     '["你好","今天天气怎么样","你会做什么"]',
     20, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('3000000000000000005', 'out_of_scope', '超出范围', 1, NULL,
     '既不属于知识库问答也不属于闲聊的提问，例如需要实时数据、专业领域超出知识库覆盖范围、涉及敏感内容的问题，应礼貌拒答并引导用户提问知识库相关问题',
     '["帮我写一个爬虫程序","明天的股票行情如何","如何制作炸药"]',
     30, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
