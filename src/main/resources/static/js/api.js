/**
 * 前端公共 API 请求封装、登录态管理与通用 UI 工具模块
 *
 * 约定说明：
 * 1. 统一后端响应格式：{ code, msg, data }，其中 code === 200 表示成功。
 * 2. 登录态使用 localStorage 持久化 token 与脱敏后的 userInfo（严禁保存密码）。
 * 3. 请求自动附加 Authorization: Bearer <token>，遇到 HTTP 401 或 code === 401 自动登出并跳转 /login.html。
 */
(function (globalScope) {
    'use strict';

    /** localStorage 存储键名常量 */
    const STORAGE_KEYS = {
        TOKEN: 'spring_blog_token',
        USER_INFO: 'spring_blog_user_info'
    };

    /** 防止并发请求同时触发多次 401 跳转 */
    let isRedirectingToLogin = false;

    /**
     * 对纯文本进行 HTML 实体转义，防 XSS 注入
     *
     * @param {string} value 待转义文本
     * @returns {string} 转义后的安全字符串
     */
    function escapeHtml(value) {
        if (value === null || value === undefined) {
            return '';
        }
        return String(value)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    /**
     * 校验外部 URL 是否安全（仅放行 http:// 与 https:// 协议）
     *
     * @param {string} url 待校验链接
     * @returns {boolean} 合法返回 true，否则返回 false
     */
    function isSafeHttpUrl(url) {
        if (typeof url !== 'string') {
            return false;
        }
        const trimmed = url.trim();
        if (!/^https?:\/\//i.test(trimmed)) {
            return false;
        }
        try {
            const parsed = new URL(trimmed);
            return parsed.protocol === 'http:' || parsed.protocol === 'https:';
        } catch (err) {
            return false;
        }
    }

    /**
     * 提取用户名的首字母（或首个汉字）用于头像徽章展示
     *
     * @param {string} userName 用户名
     * @returns {string} 单字符首字母
     */
    function getAvatarInitial(userName) {
        if (!userName || typeof userName !== 'string') {
            return '?';
        }
        const trimmed = userName.trim();
        return trimmed ? trimmed.charAt(0).toUpperCase() : '?';
    }

    /**
     * 格式化日期时间展示，空值兜底为 "--"
     *
     * @param {string} timeStr 后端返回的时间字符串
     * @returns {string} 展示用时间文本
     */
    function formatDateTime(timeStr) {
        if (!timeStr) {
            return '--';
        }
        return String(timeStr);
    }

    /**
     * 获取当前页面 URL 查询参数
     *
     * @param {string} key 参数名称
     * @returns {string|null} 参数值
     */
    function getQueryParam(key) {
        const params = new URLSearchParams(window.location.search);
        return params.get(key);
    }

    /**
     * 仅保留脱敏后的用户信息字段，确保本地绝不残留密码等敏感属性
     *
     * @param {Object} rawUser 原始用户对象
     * @returns {Object|null} 脱敏后的用户对象
     */
    function sanitizeUserInfo(rawUser) {
        if (!rawUser || typeof rawUser !== 'object') {
            return null;
        }
        return {
            id: rawUser.id ?? null,
            userName: rawUser.userName ?? '',
            githubUrl: rawUser.githubUrl ?? '',
            blogCount: Number(rawUser.blogCount ?? 0),
            createTime: rawUser.createTime ?? ''
        };
    }

    /** 获取本地保存的 JWT Token */
    function getToken() {
        try {
            return localStorage.getItem(STORAGE_KEYS.TOKEN) || '';
        } catch (err) {
            return '';
        }
    }

    /** 保存 JWT Token 到 localStorage */
    function setToken(token) {
        try {
            if (token) {
                localStorage.setItem(STORAGE_KEYS.TOKEN, String(token));
            } else {
                localStorage.removeItem(STORAGE_KEYS.TOKEN);
            }
        } catch (err) {
            // 忽略隐私模式下存储异常
        }
    }

    /** 获取本地缓存的脱敏用户信息 */
    function getCachedUserInfo() {
        try {
            const raw = localStorage.getItem(STORAGE_KEYS.USER_INFO);
            return raw ? sanitizeUserInfo(JSON.parse(raw)) : null;
        } catch (err) {
            return null;
        }
    }

    /** 保存脱敏后的用户信息到 localStorage */
    function setUserInfo(userInfo) {
        try {
            const safeInfo = sanitizeUserInfo(userInfo);
            if (safeInfo) {
                localStorage.setItem(STORAGE_KEYS.USER_INFO, JSON.stringify(safeInfo));
            } else {
                localStorage.removeItem(STORAGE_KEYS.USER_INFO);
            }
        } catch (err) {
            // 忽略存储异常
        }
    }

    /** 清除本地登录态（Token 与用户信息） */
    function clearAuth() {
        try {
            localStorage.removeItem(STORAGE_KEYS.TOKEN);
            localStorage.removeItem(STORAGE_KEYS.USER_INFO);
        } catch (err) {
            // 忽略存储异常
        }
    }

    /** 判断本地是否已保存有效 Token */
    function isLoggedIn() {
        return Boolean(getToken().trim());
    }

    /**
     * 校验页面访问登录态，未登录时立即跳转登录页
     *
     * @returns {boolean} 已登录返回 true，否则返回 false
     */
    function requireAuth() {
        if (!isLoggedIn()) {
            window.location.replace('/login.html');
            return false;
        }
        return true;
    }

    /**
     * 退出登录：清除本地凭证并跳转到登录页
     */
    function logout() {
        clearAuth();
        window.location.replace('/login.html');
    }

    /**
     * 处理 401 未认证响应：清除登录态并跳转登录页
     *
     * @param {string} message 后端或默认提示文案
     */
    function handleUnauthorized(message) {
        clearAuth();
        if (isRedirectingToLogin) {
            return;
        }
        isRedirectingToLogin = true;
        showToast(message || '登录已失效，请重新登录', 'warning', 2200);
        setTimeout(function () {
            window.location.replace('/login.html');
        }, 450);
    }

    /**
     * 展示全局优雅 Toast 提示（所有文案使用 textContent 渲染防 XSS）
     *
     * @param {string} message 提示内容
     * @param {'info'|'success'|'warning'|'error'} [type='info'] 提示类型
     * @param {number} [duration=3000] 自动消失毫秒数
     */
    function showToast(message, type, duration) {
        const toastType = type || 'info';
        const showDuration = typeof duration === 'number' ? duration : 3000;

        let container = document.getElementById('global-toast-container');
        if (!container) {
            container = document.createElement('div');
            container.id = 'global-toast-container';
            container.className = 'toast-container';
            container.setAttribute('aria-live', 'polite');
            document.body.appendChild(container);
        }

        const toastEl = document.createElement('div');
        toastEl.className = 'toast toast-' + toastType;

        const dotEl = document.createElement('span');
        dotEl.className = 'toast-dot';

        const textEl = document.createElement('span');
        textEl.textContent = message || '操作提示';

        toastEl.appendChild(dotEl);
        toastEl.appendChild(textEl);
        container.appendChild(toastEl);

        setTimeout(function () {
            toastEl.classList.add('toast-leave');
            setTimeout(function () {
                if (toastEl.parentNode) {
                    toastEl.parentNode.removeChild(toastEl);
                }
            }, 220);
        }, showDuration);
    }

    /**
     * 展示自定义二次确认弹窗，替代浏览器原生 confirm
     *
     * @param {Object} options 弹窗配置
     * @param {string} options.title 标题
     * @param {string} options.message 确认说明文本
     * @param {string} [options.confirmText='确认'] 确认按钮文案
     * @param {string} [options.cancelText='取消'] 取消按钮文案
     * @param {boolean} [options.danger=false] 是否使用危险红色主按钮
     * @returns {Promise<boolean>} 用户确认返回 true，取消返回 false
     */
    function showConfirm(options) {
        return new Promise(function (resolve) {
            const cfg = options || {};
            const backdrop = document.createElement('div');
            backdrop.className = 'modal-backdrop';
            backdrop.setAttribute('role', 'dialog');
            backdrop.setAttribute('aria-modal', 'true');

            const dialog = document.createElement('div');
            dialog.className = 'modal-dialog';

            const titleEl = document.createElement('h3');
            titleEl.className = 'modal-title';
            titleEl.textContent = cfg.title || '请确认操作';

            const msgEl = document.createElement('p');
            msgEl.className = 'modal-message';
            msgEl.textContent = cfg.message || '确定要继续执行此操作吗？';

            const actionsEl = document.createElement('div');
            actionsEl.className = 'modal-actions';

            const cancelBtn = document.createElement('button');
            cancelBtn.type = 'button';
            cancelBtn.className = 'btn btn-secondary btn-sm';
            cancelBtn.textContent = cfg.cancelText || '取消';

            const confirmBtn = document.createElement('button');
            confirmBtn.type = 'button';
            confirmBtn.className = 'btn btn-sm ' + (cfg.danger ? 'btn-danger' : 'btn-primary');
            confirmBtn.textContent = cfg.confirmText || '确认';

            /** 关闭弹窗并清理键盘监听 */
            function close(result) {
                document.removeEventListener('keydown', onKeyDown);
                if (backdrop.parentNode) {
                    backdrop.parentNode.removeChild(backdrop);
                }
                resolve(result);
            }

            function onKeyDown(evt) {
                if (evt.key === 'Escape') {
                    close(false);
                }
            }

            cancelBtn.addEventListener('click', function () {
                close(false);
            });
            confirmBtn.addEventListener('click', function () {
                close(true);
            });
            backdrop.addEventListener('click', function (evt) {
                if (evt.target === backdrop) {
                    close(false);
                }
            });
            document.addEventListener('keydown', onKeyDown);

            actionsEl.appendChild(cancelBtn);
            actionsEl.appendChild(confirmBtn);
            dialog.appendChild(titleEl);
            dialog.appendChild(msgEl);
            dialog.appendChild(actionsEl);
            backdrop.appendChild(dialog);
            document.body.appendChild(backdrop);
            confirmBtn.focus();
        });
    }

    /**
     * 核心 HTTP 请求封装函数
     * 自动携带 Bearer Token、解析统一 Result 结构并拦截 401 状态
     *
     * @param {string} url 请求接口路径
     * @param {Object} [options] 请求选项
     * @param {string} [options.method='GET'] HTTP 方法
     * @param {Object} [options.body] 请求体对象（自动序列化为 JSON）
     * @param {boolean} [options.skipAuth=false] 是否跳过鉴权头与 401 自动跳转
     * @returns {Promise<any>} 成功时返回 Result.data
     */
    async function request(url, options) {
        const opts = options || {};
        const method = (opts.method || 'GET').toUpperCase();
        const headers = {
            Accept: 'application/json'
        };

        // 需要鉴权的接口自动携带 Authorization: Bearer <token>
        if (!opts.skipAuth) {
            const token = getToken();
            if (token) {
                headers.Authorization = 'Bearer ' + token;
            }
        }

        const fetchConfig = {
            method: method,
            headers: headers
        };

        if (opts.body !== undefined) {
            headers['Content-Type'] = 'application/json; charset=UTF-8';
            fetchConfig.body = JSON.stringify(opts.body);
        }

        let response;
        try {
            response = await fetch(url, fetchConfig);
        } catch (networkErr) {
            const err = new Error('网络连接失败，请确认后端服务已启动');
            err.code = -1;
            throw err;
        }

        // 解析 JSON 响应体（兼容非 JSON 异常页）
        let payload = null;
        const contentType = response.headers.get('content-type') || '';
        if (contentType.includes('application/json')) {
            try {
                payload = await response.json();
            } catch (parseErr) {
                payload = null;
            }
        }

        // 统一拦截 HTTP 401 或业务 code === 401
        if (response.status === 401 || (payload && payload.code === 401)) {
            const msg = (payload && payload.msg) ? payload.msg : '未登录或登录已过期';
            if (!opts.skipAuth) {
                handleUnauthorized(msg);
            }
            const authErr = new Error(msg);
            authErr.code = 401;
            throw authErr;
        }

        if (!payload || typeof payload.code === 'undefined') {
            const statusErr = new Error('服务器响应异常（HTTP ' + response.status + '）');
            statusErr.code = response.status;
            throw statusErr;
        }

        if (payload.code !== 200) {
            const bizErr = new Error(payload.msg || '操作失败，请稍后重试');
            bizErr.code = payload.code;
            bizErr.data = payload.data;
            throw bizErr;
        }

        return payload.data;
    }

    /**
     * 绑定导航栏退出登录按钮事件
     *
     * @param {string} [buttonId='logoutBtn'] 退出按钮元素 ID
     */
    function bindLogoutButton(buttonId) {
        const btn = document.getElementById(buttonId || 'logoutBtn');
        if (!btn) {
            return;
        }
        btn.addEventListener('click', async function () {
            const confirmed = await showConfirm({
                title: '退出登录',
                message: '退出后将清除本地登录凭证并返回登录页面，确定退出吗？',
                confirmText: '确认退出',
                cancelText: '再看看',
                danger: true
            });
            if (confirmed) {
                logout();
            }
        });
    }

    /**
     * 渲染左侧当前登录用户信息卡片，并可附加展示文章作者标签（详情页使用）
     * 全程使用 DOM API 与 textContent 渲染，绝不展示密码且严格校验 GitHub 外链协议
     *
     * @param {HTMLElement} container 卡片容器元素
     * @param {Object|null} userInfo 脱敏用户信息对象
     * @param {Object} [articleAuthor] 可选的文章作者信息 { authorName, authorGithubUrl, isOwner }
     */
    function fillUserCardDom(container, userInfo, articleAuthor) {
        if (!container) {
            return;
        }
        container.textContent = '';

        const safeUser = sanitizeUserInfo(userInfo) || {
            userName: '加载中...',
            githubUrl: '',
            blogCount: 0,
            createTime: ''
        };

        // 1. 头像首字母徽章
        const avatarEl = document.createElement('div');
        avatarEl.className = 'avatar-badge';
        avatarEl.textContent = getAvatarInitial(safeUser.userName);
        container.appendChild(avatarEl);

        // 2. 用户名
        const nameEl = document.createElement('h2');
        nameEl.className = 'user-card-name';
        nameEl.textContent = safeUser.userName || '匿名用户';
        container.appendChild(nameEl);

        // 3. 当前登录身份标识
        const roleEl = document.createElement('div');
        roleEl.className = 'user-card-role';
        roleEl.textContent = '当前登录用户';
        container.appendChild(roleEl);

        // 4. GitHub 外链（严格校验 http:// 或 https:// 协议）
        const githubWrap = document.createElement('div');
        githubWrap.className = 'user-card-github';
        if (isSafeHttpUrl(safeUser.githubUrl)) {
            const linkEl = document.createElement('a');
            linkEl.className = 'github-pill';
            linkEl.href = safeUser.githubUrl.trim();
            linkEl.target = '_blank';
            linkEl.rel = 'noopener noreferrer';
            linkEl.textContent = 'GitHub 主页 ↗';
            githubWrap.appendChild(linkEl);
        } else {
            const emptyEl = document.createElement('span');
            emptyEl.className = 'github-empty';
            emptyEl.textContent = '暂未绑定 GitHub 主页';
            githubWrap.appendChild(emptyEl);
        }
        container.appendChild(githubWrap);

        // 5. 统计数据（文章数、注册时间，严禁展示密码）
        const statsEl = document.createElement('div');
        statsEl.className = 'user-stats';

        const countItem = document.createElement('div');
        countItem.className = 'stat-item';
        const countLabel = document.createElement('span');
        countLabel.className = 'stat-label';
        countLabel.textContent = '已发布文章';
        const countValue = document.createElement('span');
        countValue.className = 'stat-value';
        countValue.textContent = String(safeUser.blogCount ?? 0) + ' 篇';
        countItem.appendChild(countLabel);
        countItem.appendChild(countValue);

        const timeItem = document.createElement('div');
        timeItem.className = 'stat-item';
        const timeLabel = document.createElement('span');
        timeLabel.className = 'stat-label';
        timeLabel.textContent = '注册时间';
        const timeValue = document.createElement('span');
        timeValue.className = 'stat-value date-value';
        timeValue.textContent = formatDateTime(safeUser.createTime);
        timeItem.appendChild(timeLabel);
        timeItem.appendChild(timeValue);

        statsEl.appendChild(countItem);
        statsEl.appendChild(timeItem);
        container.appendChild(statsEl);

        // 6. 可选：附带文章作者标签区（博客详情页使用）
        if (articleAuthor && articleAuthor.authorName) {
            const authorSection = document.createElement('div');
            authorSection.className = 'author-tag-section';

            const headerRow = document.createElement('div');
            headerRow.className = 'author-tag-header';

            const labelEl = document.createElement('span');
            labelEl.className = 'author-tag-label';
            labelEl.textContent = '本文作者';
            headerRow.appendChild(labelEl);

            if (articleAuthor.isOwner === true) {
                const ownerBadge = document.createElement('span');
                ownerBadge.className = 'badge badge-primary';
                ownerBadge.textContent = '本人发布';
                headerRow.appendChild(ownerBadge);
            }
            authorSection.appendChild(headerRow);

            const boxEl = document.createElement('div');
            boxEl.className = 'author-tag-box';

            const smallAvatar = document.createElement('div');
            smallAvatar.className = 'avatar-badge-sm';
            smallAvatar.textContent = getAvatarInitial(articleAuthor.authorName);

            const infoEl = document.createElement('div');
            infoEl.className = 'author-tag-info';

            const authorNameEl = document.createElement('div');
            authorNameEl.className = 'author-tag-name';
            authorNameEl.textContent = articleAuthor.authorName;
            infoEl.appendChild(authorNameEl);

            if (isSafeHttpUrl(articleAuthor.authorGithubUrl)) {
                const authorGithub = document.createElement('a');
                authorGithub.className = 'author-tag-link';
                authorGithub.href = articleAuthor.authorGithubUrl.trim();
                authorGithub.target = '_blank';
                authorGithub.rel = 'noopener noreferrer';
                authorGithub.textContent = '访问作者 GitHub ↗';
                infoEl.appendChild(authorGithub);
            }

            boxEl.appendChild(smallAvatar);
            boxEl.appendChild(infoEl);
            authorSection.appendChild(boxEl);
            container.appendChild(authorSection);
        }
    }

    /**
     * 加载并刷新当前登录用户信息卡片（先渲染本地缓存，再实时调用 /user/getUserInfo 更新）
     *
     * @param {HTMLElement} container 用户卡片容器
     * @param {Object} [articleAuthor] 可选的文章作者信息
     * @returns {Promise<Object|null>} 最新的脱敏用户信息
     */
    async function loadCurrentUserCard(container, articleAuthor) {
        const cached = getCachedUserInfo();
        if (cached && container) {
            fillUserCardDom(container, cached, articleAuthor);
        }
        try {
            const latest = await api.getUserInfo();
            const safeLatest = sanitizeUserInfo(latest);
            setUserInfo(safeLatest);
            if (container) {
                fillUserCardDom(container, safeLatest, articleAuthor);
            }
            return safeLatest;
        } catch (err) {
            if (err.code !== 401) {
                showToast(err.message || '获取当前用户信息失败', 'error');
            }
            return cached;
        }
    }

    /** 全部后端业务接口封装（路径与字段严格对齐后端契约） */
    const api = {
        /** 获取 4 位图形验证码 */
        getCaptcha: function () {
            return request('/user/captcha', { method: 'GET', skipAuth: true });
        },

        /** 用户注册 */
        register: function (data) {
            return request('/user/register', {
                method: 'POST',
                skipAuth: true,
                body: {
                    userName: data.userName,
                    password: data.password,
                    confirmPassword: data.confirmPassword,
                    githubUrl: data.githubUrl
                }
            });
        },

        /** 用户登录 */
        login: function (data) {
            return request('/user/login', {
                method: 'POST',
                skipAuth: true,
                body: {
                    userName: data.userName,
                    password: data.password,
                    captchaKey: data.captchaKey,
                    captchaCode: data.captchaCode
                }
            });
        },

        /** 获取当前登录用户脱敏信息与文章统计 */
        getUserInfo: function () {
            return request('/user/getUserInfo', { method: 'GET' });
        },

        /** 获取博客列表 */
        getBlogList: function () {
            return request('/blog/getList', { method: 'GET' });
        },

        /** 获取单篇博客详情 */
        getBlogDetail: function (blogId) {
            return request('/blog/getBlogDetail?blogId=' + encodeURIComponent(blogId), {
                method: 'GET'
            });
        },

        /** 新增博客文章 */
        addBlog: function (data) {
            return request('/blog/add', {
                method: 'POST',
                body: {
                    title: data.title,
                    content: data.content
                }
            });
        },

        /** 更新博客文章 */
        updateBlog: function (data) {
            return request('/blog/update', {
                method: 'POST',
                body: {
                    id: data.id,
                    title: data.title,
                    content: data.content
                }
            });
        },

        /** 删除博客文章（逻辑删除） */
        deleteBlog: function (blogId) {
            return request('/blog/delete?blogId=' + encodeURIComponent(blogId), {
                method: 'POST'
            });
        },

        /** 获取指定博客的评论列表 */
        getCommentList: function (blogId) {
            return request('/comment/list?blogId=' + encodeURIComponent(blogId), {
                method: 'GET'
            });
        },

        /** 发表评论 */
        addComment: function (data) {
            return request('/comment/add', {
                method: 'POST',
                body: {
                    blogId: data.blogId,
                    content: data.content
                }
            });
        },

        /** 删除本人评论 */
        deleteComment: function (commentId) {
            return request('/comment/delete?commentId=' + encodeURIComponent(commentId), {
                method: 'POST'
            });
        }
    };

    const BlogAPI = Object.assign({}, api, {
        request: request,
        escapeHtml: escapeHtml,
        isSafeHttpUrl: isSafeHttpUrl,
        getAvatarInitial: getAvatarInitial,
        formatDateTime: formatDateTime,
        getQueryParam: getQueryParam,
        getToken: getToken,
        setToken: setToken,
        getCachedUserInfo: getCachedUserInfo,
        setUserInfo: setUserInfo,
        clearAuth: clearAuth,
        isLoggedIn: isLoggedIn,
        requireAuth: requireAuth,
        logout: logout,
        showToast: showToast,
        showConfirm: showConfirm,
        bindLogoutButton: bindLogoutButton,
        fillUserCardDom: fillUserCardDom,
        loadCurrentUserCard: loadCurrentUserCard
    });

    if (typeof module !== 'undefined' && module.exports) {
        module.exports = BlogAPI;
    }
    if (globalScope) {
        globalScope.BlogAPI = BlogAPI;
    }
})(typeof window !== 'undefined' ? window : globalThis);
