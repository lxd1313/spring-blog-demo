/**
 * 前端公共 API、鉴权状态、原生模态框、Spotlight 光标聚光与轻提示封装
 *
 * 约定：
 * 1. 后端统一返回 { code, msg, data }，code === 200 表示成功；
 * 2. 登录态保存在 localStorage（token + userId），不保存密码；
 * 3. 每个请求自动附带 Authorization: Bearer <token>；
 * 4. 收到 HTTP 401 视为登录失效，清空登录态并带来源地址跳转登录页。
 */
(function (global) {
    'use strict';

    const TOKEN_KEY = 'blog_token';
    const USER_ID_KEY = 'blog_user_id';
    const LOGIN_PAGE = 'login.html';
    const LIST_PAGE = 'blog_list.html';
    const DETAIL_PAGE = 'blog_detail.html';
    const EDIT_PAGE = 'blog_edit.html';
    const PROFILE_PAGE = 'profile.html';
    const AUTHOR_PAGE = 'author.html';
    const ARCHIVE_PAGE = 'archive.html';

    let redirecting = false;

    /* ==================== 登录态 ==================== */

    function getToken() {
        return localStorage.getItem(TOKEN_KEY);
    }

    function getUserId() {
        const value = localStorage.getItem(USER_ID_KEY);
        if (value === null || value === '') {
            return null;
        }
        const num = Number(value);
        return Number.isFinite(num) ? num : null;
    }

    function saveLogin(token, userId) {
        localStorage.setItem(TOKEN_KEY, token);
        localStorage.setItem(USER_ID_KEY, String(userId));
    }

    function clearLogin() {
        localStorage.removeItem(TOKEN_KEY);
        localStorage.removeItem(USER_ID_KEY);
    }

    function isLogin() {
        return !!getToken();
    }

    function isCurrentUser(userId) {
        const currentId = getUserId();
        return currentId !== null && userId != null && Number(userId) === Number(currentId);
    }

    function getEditDraftKey(blogId) {
        const currentId = getUserId();
        const userPart = currentId != null ? currentId : 'guest';
        return 'blog_edit_draft_u_' + userPart + '_b_' + String(blogId);
    }

    function clearEditDraft(blogId) {
        if (blogId == null) {
            return;
        }
        try {
            localStorage.removeItem(getEditDraftKey(blogId));
        } catch (e) {
            // 忽略本地存储清理异常
        }
    }

    function requireLogin() {
        if (!isLogin()) {
            redirectToLogin();
            return false;
        }
        return true;
    }

    function logout() {
        clearLogin();
        location.href = LOGIN_PAGE;
    }

    function redirectToLogin() {
        if (redirecting) {
            return;
        }
        redirecting = true;
        clearLogin();
        const from = encodeURIComponent(location.pathname + location.search);
        location.href = LOGIN_PAGE + '?from=' + from;
    }

    /* ==================== 统一请求 ==================== */

    async function request(url, options) {
        const opts = options || {};
        const headers = Object.assign({ 'Content-Type': 'application/json' }, opts.headers || {});

        const token = getToken();
        if (token) {
            headers['Authorization'] = 'Bearer ' + token;
        }

        let response;
        try {
            response = await fetch(url, Object.assign({}, opts, { headers: headers }));
        } catch (e) {
            throw new Error('网络异常，请确认后端服务已启动');
        }

        if (response.status === 401) {
            if (opts.skipAuthRedirect) {
                clearLogin();
            } else {
                redirectToLogin();
            }
            throw new Error('登录已失效，请重新登录');
        }

        let body;
        try {
            body = await response.json();
        } catch (e) {
            throw new Error('服务响应异常（HTTP ' + response.status + '）');
        }

        if (!body || body.code !== 200) {
            throw new Error((body && body.msg) || ('请求失败（HTTP ' + response.status + '）'));
        }
        return body.data;
    }

    /* ==================== 业务接口 ==================== */

    const api = {
        getCaptcha: function () {
            return request('/user/captcha', { method: 'GET' });
        },

        login: function (userName, password, captchaKey, captchaCode) {
            return request('/user/login', {
                method: 'POST',
                body: JSON.stringify({
                    userName: userName,
                    password: password,
                    captchaKey: captchaKey,
                    captchaCode: captchaCode
                })
            });
        },

        register: function (payload) {
            return request('/user/register', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        getBlogList: function () {
            return request('/blog/getList', { method: 'GET' });
        },

        getBlogPage: function (params) {
            const query = new URLSearchParams();
            if (params) {
                if (params.pageNum != null) {
                    query.set('pageNum', String(params.pageNum));
                }
                if (params.pageSize != null) {
                    query.set('pageSize', String(params.pageSize));
                }
                if (params.keyword != null && String(params.keyword).trim() !== '') {
                    query.set('keyword', String(params.keyword).trim());
                }
                if (params.mine) {
                    query.set('mine', 'true');
                }
                if (params.authorId != null && params.authorId !== '') {
                    query.set('authorId', String(params.authorId));
                }
                if (params.categoryId != null && params.categoryId !== '') {
                    query.set('categoryId', String(params.categoryId));
                }
                if (params.tagId != null && params.tagId !== '') {
                    query.set('tagId', String(params.tagId));
                }
                if (params.sort) {
                    query.set('sort', String(params.sort));
                }
                if (params.year != null && params.year !== '') {
                    query.set('year', String(params.year));
                }
                if (params.month != null && params.month !== '') {
                    query.set('month', String(params.month));
                }
            }
            const qs = query.toString();
            return request('/blog/getPage' + (qs ? '?' + qs : ''), { method: 'GET' });
        },

        getBlogDetail: function (blogId) {
            return request('/blog/getBlogDetail?blogId=' + encodeURIComponent(blogId), { method: 'GET' });
        },

        getBlogArchive: function (params) {
            const query = new URLSearchParams();
            if (params) {
                if (params.authorId != null && params.authorId !== '') {
                    query.set('authorId', String(params.authorId));
                }
                if (params.categoryId != null && params.categoryId !== '') {
                    query.set('categoryId', String(params.categoryId));
                }
                if (params.tagId != null && params.tagId !== '') {
                    query.set('tagId', String(params.tagId));
                }
            }
            const qs = query.toString();
            return request('/blog/archive' + (qs ? '?' + qs : ''), { method: 'GET' });
        },

        getCategories: function () {
            return request('/category/list', { method: 'GET' });
        },

        createCategory: function (payload) {
            return request('/category/create', {
                method: 'POST',
                body: JSON.stringify({
                    name: payload.name,
                    description: payload.description || null
                })
            });
        },

        getTags: function (onlyUsed) {
            const qs = onlyUsed ? '?onlyUsed=true' : '';
            return request('/tag/list' + qs, { method: 'GET' });
        },

        addBlog: async function (payload) {
            const userId = payload && payload.userId != null ? payload.userId : getUserId();
            const body = {
                userId: userId,
                title: payload.title,
                content: payload.content
            };
            if (payload.categoryId != null && payload.categoryId !== '') {
                body.categoryId = Number(payload.categoryId);
            }
            if (payload.summary != null) {
                body.summary = payload.summary;
            }
            if (Array.isArray(payload.tags)) {
                body.tags = payload.tags;
            }
            const result = await request('/blog/addBlog', {
                method: 'POST',
                body: JSON.stringify(body)
            });
            if (result === false) {
                throw new Error('发布失败，请稍后重试');
            }
            return result;
        },

        updateBlog: async function (payload) {
            const body = {
                id: Number(payload.id),
                title: payload.title,
                content: payload.content
            };
            if (payload.updateMeta) {
                body.updateMeta = true;
                body.categoryId = payload.categoryId != null && payload.categoryId !== '' ? Number(payload.categoryId) : null;
                body.summary = payload.summary != null ? payload.summary : '';
                body.tags = Array.isArray(payload.tags) ? payload.tags : [];
            } else {
                if (payload.categoryId != null && payload.categoryId !== '') {
                    body.categoryId = Number(payload.categoryId);
                }
                if (payload.summary != null) {
                    body.summary = payload.summary;
                }
                if (Array.isArray(payload.tags)) {
                    body.tags = payload.tags;
                }
            }
            const result = await request('/blog/update', {
                method: 'POST',
                body: JSON.stringify(body)
            });
            if (result === false) {
                throw new Error('保存修改失败，请确认文章状态后重试');
            }
            return result;
        },

        deleteBlog: async function (blogId) {
            const result = await request('/blog/delete?blogId=' + encodeURIComponent(blogId), {
                method: 'POST'
            });
            if (result === false) {
                throw new Error('删除失败，文章可能已被删除或服务端未成功更新');
            }
            return result;
        },

        getUserInfo: function (userId) {
            return request('/user/getUserInfo?userId=' + encodeURIComponent(userId), { method: 'GET' });
        },

        getAuthorInfo: function (blogId) {
            return request('/user/getAuthorInfo?blogId=' + encodeURIComponent(blogId), { method: 'GET' });
        },

        getCurrentUser: function (options) {
            return request('/user/getCurrentUser', Object.assign({ method: 'GET' }, options || {}));
        },

        updateProfile: function (payload) {
            return request('/user/updateProfile', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        changePassword: function (payload) {
            return request('/user/changePassword', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        getAiStatus: function () {
            return request('/ai/status', { method: 'GET' });
        },

        suggestBlogMeta: function (payload) {
            return request('/ai/suggest-meta', {
                method: 'POST',
                body: JSON.stringify({
                    title: payload.title || '',
                    content: payload.content || ''
                })
            });
        },

        /**
         * POST SSE 流式调用 AI 写作助手（携带 Authorization，支持 AbortSignal 中断）
         */
        streamAiWrite: async function (payload, callbacks) {
            const cb = callbacks || {};
            const headers = {
                'Content-Type': 'application/json',
                'Accept': 'text/event-stream'
            };
            const token = getToken();
            if (token) {
                headers['Authorization'] = 'Bearer ' + token;
            }

            let response;
            try {
                response = await fetch('/ai/write/stream', {
                    method: 'POST',
                    headers: headers,
                    body: JSON.stringify(payload || {}),
                    signal: cb.signal
                });
            } catch (e) {
                if (e && e.name === 'AbortError') {
                    return;
                }
                throw new Error('网络异常，请确认后端服务已启动');
            }

            if (response.status === 401) {
                redirectToLogin();
                throw new Error('登录已失效，请重新登录');
            }

            const contentType = (response.headers.get('content-type') || '').toLowerCase();
            if (!response.ok || !contentType.includes('text/event-stream')) {
                let errMsg = 'AI 生成失败（HTTP ' + response.status + '）';
                try {
                    const body = await response.json();
                    if (body && body.msg) {
                        errMsg = body.msg;
                    }
                } catch (e) {
                    // 忽略非 JSON 错误体
                }
                throw new Error(errMsg);
            }

            const reader = response.body.getReader();
            const decoder = new TextDecoder('utf-8');
            let buffer = '';

            function processFrame(rawFrame) {
                if (!rawFrame.trim()) {
                    return;
                }
                let eventName = 'message';
                const dataLines = [];
                rawFrame.split(/\r?\n/).forEach(function (line) {
                    if (line.startsWith('event:')) {
                        eventName = line.slice(6).trim();
                    } else if (line.startsWith('data:')) {
                        dataLines.push(line.slice(5).trim());
                    }
                });
                const rawData = dataLines.join('\n');
                if (!rawData) {
                    return;
                }
                let parsed = null;
                try {
                    parsed = JSON.parse(rawData);
                } catch (e) {
                    parsed = { content: rawData };
                }

                if (eventName === 'delta') {
                    if (cb.onDelta && parsed && parsed.content) {
                        cb.onDelta(parsed.content);
                    }
                } else if (eventName === 'done') {
                    if (cb.onDone) {
                        cb.onDone(parsed || {});
                    }
                } else if (eventName === 'error') {
                    const msg = (parsed && parsed.message) || 'AI 生成失败，请稍后重试';
                    throw new Error(msg);
                }
            }

            while (true) {
                const chunk = await reader.read();
                if (chunk.done) {
                    break;
                }
                buffer += decoder.decode(chunk.value, { stream: true });
                const frames = buffer.split(/\r?\n\r?\n/);
                buffer = frames.pop() || '';
                for (let i = 0; i < frames.length; i++) {
                    processFrame(frames[i]);
                }
            }
            buffer += decoder.decode();
            if (buffer.trim()) {
                processFrame(buffer);
            }
        }
    };

    /* ==================== 工具与光感微交互 ==================== */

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

    function safeExternalUrl(raw) {
        if (!raw) {
            return '';
        }
        try {
            const parsed = new URL(String(raw).trim());
            if (parsed.protocol === 'http:' || parsed.protocol === 'https:') {
                return parsed.href;
            }
        } catch (e) {
            return '';
        }
        return '';
    }

    function formatDate(raw, withTime) {
        if (!raw) {
            return '未知时间';
        }
        const normalized = String(raw).replace('T', ' ').trim();
        const match = normalized.match(/^(\d{4})-(\d{2})-(\d{2})(?:\s+(\d{2}):(\d{2}))?/);
        if (!match) {
            return normalized;
        }
        const datePart = match[1] + ' 年 ' + Number(match[2]) + ' 月 ' + Number(match[3]) + ' 日';
        if (withTime && match[4] && match[5]) {
            return datePart + ' ' + match[4] + ':' + match[5];
        }
        return datePart;
    }

    function formatCount(value) {
        const num = Number(value || 0);
        if (!Number.isFinite(num) || num <= 0) {
            return '0';
        }
        if (num >= 10000) {
            return (num / 10000).toFixed(1).replace(/\.0$/, '') + 'w';
        }
        if (num >= 1000) {
            return num.toLocaleString('zh-CN');
        }
        return String(num);
    }

    function estimateMinutes(wordCount) {
        const chars = Number(wordCount || 0);
        return Math.max(1, Math.ceil(chars / 320));
    }

    function authorPageUrl(userId) {
        if (userId == null || userId === '') {
            return LIST_PAGE;
        }
        return AUTHOR_PAGE + '?userId=' + encodeURIComponent(userId);
    }

    function bindHeaderScroll(headerEl) {
        if (!headerEl) {
            return;
        }
        const update = function () {
            headerEl.classList.toggle('is-scrolled', window.scrollY > 8);
        };
        update();
        window.addEventListener('scroll', update, { passive: true });
    }

    /**
     * 事件委托式 Spotlight 鼠标跟随聚光跟踪（60fps rAF 节流，支持动态渲染的卡片）
     */
    let spotlightBound = false;
    function initSpotlight() {
        if (spotlightBound) {
            return;
        }
        spotlightBound = true;
        const prefersReduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        if (prefersReduced) {
            return;
        }
        let rafId = 0;
        let lastEvent = null;

        document.addEventListener('pointermove', function (event) {
            if (event.pointerType === 'touch') {
                return;
            }
            lastEvent = event;
            if (rafId) {
                return;
            }
            rafId = requestAnimationFrame(function () {
                rafId = 0;
                if (!lastEvent || !lastEvent.target || !lastEvent.target.closest) {
                    return;
                }
                const card = lastEvent.target.closest('.spotlight-card');
                if (!card) {
                    return;
                }
                const rect = card.getBoundingClientRect();
                card.style.setProperty('--mx', (lastEvent.clientX - rect.left).toFixed(1) + 'px');
                card.style.setProperty('--my', (lastEvent.clientY - rect.top).toFixed(1) + 'px');
            });
        }, { passive: true });
    }

    /** 统一为 closedby="any" 模态框提供不支持浏览器的点击外部关闭降级 */
    function bindDialogLightDismiss(dialog) {
        if (!dialog || ('closedBy' in HTMLDialogElement.prototype)) {
            return;
        }
        const outside = function (e) {
            const rect = dialog.getBoundingClientRect();
            return (
                e.clientX < rect.left ||
                e.clientX > rect.right ||
                e.clientY < rect.top ||
                e.clientY > rect.bottom
            );
        };
        let pressedOutside = false;
        dialog.addEventListener('pointerdown', function (e) {
            pressedOutside = outside(e);
        });
        dialog.addEventListener('pointerup', function (e) {
            if (pressedOutside && outside(e)) {
                dialog.close('');
            }
            pressedOutside = false;
        });
    }

    let sharedDialog = null;

    function ensureConfirmDialog() {
        if (sharedDialog) {
            return sharedDialog;
        }
        const dialog = document.createElement('dialog');
        dialog.className = 'app-dialog';
        dialog.setAttribute('closedby', 'any');
        dialog.setAttribute('aria-labelledby', 'appConfirmTitle');
        dialog.innerHTML = '' +
            '<form method="dialog">' +
            '  <div class="dialog-body">' +
            '    <h1 id="appConfirmTitle" class="dialog-title"></h1>' +
            '    <p id="appConfirmDesc" class="dialog-desc"></p>' +
            '  </div>' +
            '  <div class="dialog-actions">' +
            '    <button type="submit" value="cancel" class="btn btn-outline" data-role="cancel" autofocus>取消</button>' +
            '    <button type="submit" value="confirm" class="btn btn-primary" data-role="confirm">确认</button>' +
            '  </div>' +
            '</form>';
        document.body.appendChild(dialog);
        bindDialogLightDismiss(dialog);
        sharedDialog = dialog;
        return dialog;
    }

    function confirmDialog(options) {
        const opts = options || {};
        const dialog = ensureConfirmDialog();
        const titleEl = dialog.querySelector('#appConfirmTitle');
        const descEl = dialog.querySelector('#appConfirmDesc');
        const cancelBtn = dialog.querySelector('[data-role="cancel"]');
        const confirmBtn = dialog.querySelector('[data-role="confirm"]');

        titleEl.textContent = opts.title || '确认操作';
        descEl.textContent = opts.message || '';
        cancelBtn.textContent = opts.cancelText || '取消';
        confirmBtn.textContent = opts.confirmText || '确认';
        confirmBtn.className = opts.danger ? 'btn btn-danger' : 'btn btn-primary';

        return new Promise(function (resolve) {
            const onClose = function () {
                const confirmed = dialog.returnValue === 'confirm';
                dialog.returnValue = '';
                resolve(confirmed);
            };
            dialog.addEventListener('close', onClose, { once: true });
            dialog.showModal();
            cancelBtn.focus();
        });
    }

    let toastContainer = null;

    function showToast(message, type) {
        if (!toastContainer) {
            toastContainer = document.createElement('div');
            toastContainer.className = 'toast-region';
            toastContainer.setAttribute('aria-live', 'polite');
            toastContainer.setAttribute('aria-atomic', 'true');
            document.body.appendChild(toastContainer);
        }

        const toast = document.createElement('div');
        toast.className = 'toast' + (type === 'success' ? ' is-success' : type === 'error' ? ' is-error' : '');
        toast.textContent = message;
        toastContainer.appendChild(toast);

        setTimeout(function () {
            toast.classList.add('is-leaving');
            setTimeout(function () {
                toast.remove();
            }, 200);
        }, 2800);
    }

    function bindFormValidationAria(form) {
        if (!form) {
            return;
        }
        const supportsUserInvalid = typeof CSS !== 'undefined' && CSS.supports && CSS.supports('selector(:user-invalid)');
        const dirtyMap = new WeakMap();

        function linkError(el, shown) {
            const errorId = el.dataset ? el.dataset.error : '';
            if (!errorId) {
                return;
            }
            const ids = (el.getAttribute('aria-describedby') || '')
                .split(/\s+/)
                .filter(function (id) { return id && id !== errorId; });
            if (shown) {
                ids.push(errorId);
            }
            if (ids.length) {
                el.setAttribute('aria-describedby', ids.join(' '));
            } else {
                el.removeAttribute('aria-describedby');
            }
        }

        function syncField(el) {
            if (!el || !el.matches || !el.matches('input, select, textarea')) {
                return;
            }
            let invalid = false;
            if (supportsUserInvalid) {
                invalid = el.matches(':user-invalid');
            } else {
                const state = dirtyMap.get(el);
                invalid = !!(state && state.blurred && state.interacted && !el.validity.valid);
                el.classList.toggle('user-invalid-fallback', invalid);
            }
            el.setAttribute('aria-invalid', invalid ? 'true' : 'false');
            linkError(el, invalid);
        }

        form.querySelectorAll('input, select, textarea').forEach(function (el) {
            el.setAttribute('aria-invalid', 'false');
        });

        form.addEventListener('input', function (e) {
            if (!supportsUserInvalid) {
                const st = dirtyMap.get(e.target) || { interacted: false, blurred: false };
                st.interacted = true;
                dirtyMap.set(e.target, st);
            }
            syncField(e.target);
        });

        form.addEventListener('blur', function (e) {
            if (!supportsUserInvalid) {
                const st = dirtyMap.get(e.target) || { interacted: false, blurred: false };
                st.blurred = true;
                dirtyMap.set(e.target, st);
            }
            syncField(e.target);
        }, true);

        form.addEventListener('invalid', function (e) {
            if (!supportsUserInvalid) {
                dirtyMap.set(e.target, { interacted: true, blurred: true });
            }
            syncField(e.target);
        }, true);
    }

    function initReadingProgress(progressEl) {
        if (!progressEl) {
            return;
        }
        const prefersReduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        if (prefersReduced) {
            return;
        }
        if (typeof CSS !== 'undefined' && CSS.supports && CSS.supports('animation-timeline', 'scroll()')) {
            return;
        }
        let ticking = false;
        const update = function () {
            ticking = false;
            const scrollable = document.documentElement.scrollHeight - window.innerHeight;
            const ratio = scrollable > 0 ? Math.min(1, Math.max(0, window.scrollY / scrollable)) : 0;
            progressEl.style.transform = 'scaleX(' + ratio.toFixed(4) + ')';
        };
        window.addEventListener('scroll', function () {
            if (!ticking) {
                ticking = true;
                requestAnimationFrame(update);
            }
        }, { passive: true });
        update();
    }

    global.Api = {
        LOGIN_PAGE: LOGIN_PAGE,
        LIST_PAGE: LIST_PAGE,
        DETAIL_PAGE: DETAIL_PAGE,
        EDIT_PAGE: EDIT_PAGE,
        PROFILE_PAGE: PROFILE_PAGE,
        AUTHOR_PAGE: AUTHOR_PAGE,
        ARCHIVE_PAGE: ARCHIVE_PAGE,
        getToken: getToken,
        getUserId: getUserId,
        saveLogin: saveLogin,
        clearLogin: clearLogin,
        isLogin: isLogin,
        isCurrentUser: isCurrentUser,
        getEditDraftKey: getEditDraftKey,
        clearEditDraft: clearEditDraft,
        requireLogin: requireLogin,
        logout: logout,
        getCaptcha: api.getCaptcha,
        login: api.login,
        register: api.register,
        getBlogList: api.getBlogList,
        getBlogPage: api.getBlogPage,
        getBlogDetail: api.getBlogDetail,
        getBlogArchive: api.getBlogArchive,
        getCategories: api.getCategories,
        createCategory: api.createCategory,
        getTags: api.getTags,
        addBlog: api.addBlog,
        updateBlog: api.updateBlog,
        deleteBlog: api.deleteBlog,
        getUserInfo: api.getUserInfo,
        getAuthorInfo: api.getAuthorInfo,
        getCurrentUser: api.getCurrentUser,
        updateProfile: api.updateProfile,
        changePassword: api.changePassword,
        getAiStatus: api.getAiStatus,
        suggestBlogMeta: api.suggestBlogMeta,
        streamAiWrite: api.streamAiWrite,
        escapeHtml: escapeHtml,
        safeExternalUrl: safeExternalUrl,
        formatDate: formatDate,
        formatCount: formatCount,
        estimateMinutes: estimateMinutes,
        authorPageUrl: authorPageUrl,
        bindHeaderScroll: bindHeaderScroll,
        initSpotlight: initSpotlight,
        bindDialogLightDismiss: bindDialogLightDismiss,
        confirmDialog: confirmDialog,
        showToast: showToast,
        bindFormValidationAria: bindFormValidationAria,
        initReadingProgress: initReadingProgress
    };
})(window);
