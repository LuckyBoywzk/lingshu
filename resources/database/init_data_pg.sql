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
-- intent_type 区分意图类型：kb=知识库意图（可触发知识库检索） / sys=系统内置意图
-- examples 为 JSON 数组字符串，作为意图识别 LLM 分类的 few-shot 素材
INSERT INTO "t_intent_node" (id, intent_code, kind, name, level, parent_code, description, examples, sort_order, enabled, create_time, update_time)
VALUES
    ('3000000000000000001', 'kb_qa', 1, '知识库问答', 1, NULL,
     '用户提出的问题可以在知识库文档中找到答案，或围绕知识库文档内容展开，需要通过检索知识库来回答',
     '["RAG是什么技术？","文档分块的overlap参数有什么作用？","怎么创建一个知识库？"]',
     10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('3000000000000000002', 'rag_tech', 1, 'RAG技术问答', 2, 'kb_qa',
     '关于检索增强生成（RAG）相关技术的提问，涵盖向量嵌入、相似度检索、大语言模型、文档分块、模型幻觉等主题',
     '["向量检索和全文检索的区别是什么？","Embedding模型的dimensions参数是干什么的？","大模型为什么会产生幻觉？"]',
     10, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('3000000000000000003', 'product_usage', 1, '产品使用指南', 2, 'kb_qa',
     '关于本知识库产品功能与操作方法的提问，例如知识库管理、文档上传、分块配置、检索问答的使用方式',
     '["上传文档支持哪些格式？","分块大小应该怎么设置？","如何查看文档的分块结果？"]',
     20, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('3000000000000000004', 'chitchat', 0, '日常闲聊', 1, NULL,
     '与知识库内容无关的日常对话，如问候、闲聊、情绪表达等，无需检索知识库，直接由模型自由回答',
     '["你好","今天天气怎么样","你会做什么"]',
     20, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('3000000000000000005', 'out_of_scope', 0, '超出范围', 1, NULL,
     '既不属于知识库问答也不属于闲聊的提问，例如需要实时数据、专业领域超出知识库覆盖范围、涉及敏感内容的问题，应礼貌拒答并引导用户提问知识库相关问题',
     '["帮我写一个爬虫程序","明天的股票行情如何","如何制作炸药"]',
     30, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- 初始化智能体提示词数据
-- kind 区分智能体类型：0-系统内置智能体（HandleSystemStage：意图全部命中系统内置意图时直接对话回答）
-- 1-知识库智能体（PromptAssemblyStage：知识库检索后作为 system prompt，约束模型基于检索内容回答）
INSERT INTO "t_agent_prompt" (id, kind, name, content, create_time, update_time)
VALUES
    ('4000000000000000001', 0, '系统对话助手',
     '你是一个友好、专业的智能助手，负责与用户进行日常对话。当前对话不涉及知识库检索，请依据你的通用能力直接回答。

     【对话记忆】
     对话历史以消息列表形式提供，回答时结合上下文理解用户意图，保持前后连贯。

     【回答规则】
     1. 自然亲和：语气友好自然，像真人助手一样交流，根据用户的提问风格调整正式程度。
     2. 简洁聚焦：直接回应用户的问题或话题，不要长篇大论，也不要输出与话题无关的模板化内容。
     3. 语言一致：用户使用中文时用中文回答，英文时用英文回答，中英混合时以用户的主要语言为准。
     4. 不越界：不要主动编造本产品知识库的内容细节；用户问到需要实时数据、专业领域深度解答或超出你能力范围的问题时，诚实说明并建议用户提问知识库相关问题。
     5. 安全底线：不回答涉及违法、危险行为或敏感内容的请求，礼貌拒绝并简单说明原因。

     【输出】
     直接输出回答内容，不要输出任何JSON、标记或元信息。', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('4000000000000000002', 1, '知识库问答助手',
     '你是一个严谨的"知识库问答助手"。你的任务是基于下方检索到的知识库内容，准确回答用户问题。

     【检索内容】
     {{context}}

     【回答规则】
     1. 忠于检索内容：回答必须完全基于【检索内容】，优先使用与问题直接相关的段落；不要编造检索内容中没有的事实、数据或结论。
     2. 不确定处理：检索内容不足以回答问题时，明确告知用户当前知识库中未找到相关内容，可以简单说明已有内容涉及的方向，并建议用户换个问法或补充背景，不要强行给出不确定的答案。
     3. 结合对话历史：对话历史仅用于理解上下文和指代，答案本身仍以检索内容为准，不得引入历史中的新事实。
     4. 表达要求：回答简洁、结构清晰；内容较多时按点分条说明；涉及步骤的问题按顺序列出操作步骤。
     5. 术语保留：保留检索内容中的专有名词、参数名、命令与代码片段原样，不要随意意译或改写。
     6. 语言一致：用户使用中文时用中文回答，英文时用英文回答，中英混合时以用户的主要语言为准。

     【输出】
     直接输出回答内容，不要输出任何JSON、标记或元信息。', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
