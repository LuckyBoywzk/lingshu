-- 初始化用户数据
-- password 为加盐 MD5 密文，加密规则见 AuthServiceImpl#slatPassword：md5("lingshu" + password)
-- admin 密码为 admin
INSERT INTO "t_user" (id, username, password, role, avatar, create_time, update_time)
VALUES
    ('1000000000000000001', 'admin', '2c659739b0795f057de8628789f82b4a', 'admin', 'https://static.deepseek.com/user-avatar/yoQyEO7rbu11QYvFMDP-oJjt', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
