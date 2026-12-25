/**
 * Markdown 解析、安全消毒（Sanitizer API + DOMPurify + 原生白名单降级）、
 * 代码块增强、纯文本摘要与阅读时长工具
 */
(function (global) {
    'use strict';

    const ALLOWED_TAGS = [
        'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
        'p', 'br', 'hr', 'blockquote',
        'ul', 'ol', 'li',
        'strong', 'b', 'em', 'i', 'del', 's', 'mark', 'sub', 'sup',
        'code', 'pre',
        'a', 'img',
        'table', 'thead', 'tbody', 'tr', 'th', 'td',
        'input', 'span', 'div'
    ];

    const ALLOWED_ATTRS = [
        'href', 'title', 'target', 'rel',
        'src', 'alt', 'width', 'height',
        'class', 'id', 'align', 'colspan', 'rowspan',
        'type', 'checked', 'disabled'
    ];

    const ALLOWED_TAG_SET = new Set(ALLOWED_TAGS);
    const ALLOWED_ATTR_SET = new Set(ALLOWED_ATTRS);

    function escapeHtml(text) {
        return String(text || '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function isSafeUrl(url, allowRelative) {
        const trimmed = String(url || '').trim();
        if (!trimmed) {
            return false;
        }
        if (allowRelative && (trimmed.startsWith('/') || trimmed.startsWith('#') || trimmed.startsWith('./') || trimmed.startsWith('../'))) {
            return true;
        }
        try {
            const parsed = new URL(trimmed, location.origin);
            return parsed.protocol === 'http:' || parsed.protocol === 'https:' || parsed.protocol === 'mailto:';
        } catch (e) {
            return false;
        }
    }

    /* ==================== 零依赖降级 Markdown 解析器 ==================== */

    function parseInlineFallback(text) {
        let out = escapeHtml(text);
        const codeTokens = [];

        // 先保护行内代码，避免内部符号被误解析
        out = out.replace(/`([^`\n]+)`/g, function (_, code) {
            const idx = codeTokens.length;
            codeTokens.push('<code>' + code + '</code>');
            return '\u0000CODE' + idx + '\u0000';
        });

        // 图片 ![alt](url)
        out = out.replace(/!\[([^\]]*)\]\(([^)\s]+)(?:\s+&quot;([^&]*)&quot;)?\)/g, function (_, alt, url, title) {
            if (!isSafeUrl(url, true)) {
                return alt;
            }
            const t = title ? ' title="' + title + '"' : '';
            return '<img src="' + url + '" alt="' + alt + '"' + t + '>';
        });

        // 链接 [text](url)
        out = out.replace(/\[([^\]]+)\]\(([^)\s]+)\)/g, function (_, label, url) {
            if (!isSafeUrl(url, true)) {
                return label;
            }
            return '<a href="' + url + '" target="_blank" rel="noopener noreferrer">' + label + '</a>';
        });

        // 粗斜体 / 粗体 / 斜体 / 删除线
        out = out.replace(/\*\*\*([^*]+)\*\*\*/g, '<strong><em>$1</em></strong>');
        out = out.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
        out = out.replace(/__([^_]+)__/g, '<strong>$1</strong>');
        out = out.replace(/(^|[^\*])\*([^*\n]+)\*/g, '$1<em>$2</em>');
        out = out.replace(/~~([^~]+)~~/g, '<del>$1</del>');

        // 还原行内代码
        out = out.replace(/\u0000CODE(\d+)\u0000/g, function (_, idx) {
            return codeTokens[Number(idx)] || '';
        });

        return out;
    }

    function parseMarkdownFallback(markdown) {
        const src = String(markdown || '').replace(/\r\n?/g, '\n');
        const lines = src.split('\n');
        const html = [];
        let i = 0;

        while (i < lines.length) {
            const line = lines[i];

            // 空行
            if (/^\s*$/.test(line)) {
                i++;
                continue;
            }

            // 围栏代码块 ```lang
            const fenceMatch = line.match(/^```([\w+-]*)\s*$/);
            if (fenceMatch) {
                const lang = fenceMatch[1] || '';
                const codeLines = [];
                i++;
                while (i < lines.length && !/^```\s*$/.test(lines[i])) {
                    codeLines.push(lines[i]);
                    i++;
                }
                i++; // 跳过结束 ```
                const cls = lang ? ' class="language-' + escapeHtml(lang) + '"' : '';
                html.push('<pre><code' + cls + '>' + escapeHtml(codeLines.join('\n')) + '</code></pre>');
                continue;
            }

            // 标题 # ~ ######
            const headingMatch = line.match(/^(#{1,6})\s+(.+?)\s*#*$/);
            if (headingMatch) {
                const level = headingMatch[1].length;
                html.push('<h' + level + '>' + parseInlineFallback(headingMatch[2]) + '</h' + level + '>');
                i++;
                continue;
            }

            // 分割线
            if (/^\s*([-*_])\s*\1\s*\1[\s\1]*$/.test(line)) {
                html.push('<hr>');
                i++;
                continue;
            }

            // 引用块
            if (/^\s*>\s?/.test(line)) {
                const quoteLines = [];
                while (i < lines.length && /^\s*>\s?/.test(lines[i])) {
                    quoteLines.push(lines[i].replace(/^\s*>\s?/, ''));
                    i++;
                }
                html.push('<blockquote>' + parseMarkdownFallback(quoteLines.join('\n')) + '</blockquote>');
                continue;
            }

            // GFM 表格
            if (
                line.includes('|') &&
                i + 1 < lines.length &&
                /^\s*\|?(\s*:?-{3,}:?\s*\|)+\s*:?-{3,}:?\s*\|?\s*$/.test(lines[i + 1])
            ) {
                const splitRow = function (row) {
                    return row.trim().replace(/^\||\|$/g, '').split('|').map(function (c) { return c.trim(); });
                };
                const headers = splitRow(line);
                i += 2;
                const rows = [];
                while (i < lines.length && lines[i].includes('|') && !/^\s*$/.test(lines[i])) {
                    rows.push(splitRow(lines[i]));
                    i++;
                }
                let tableHtml = '<table><thead><tr>';
                headers.forEach(function (h) {
                    tableHtml += '<th>' + parseInlineFallback(h) + '</th>';
                });
                tableHtml += '</tr></thead><tbody>';
                rows.forEach(function (r) {
                    tableHtml += '<tr>';
                    headers.forEach(function (_, idx) {
                        tableHtml += '<td>' + parseInlineFallback(r[idx] || '') + '</td>';
                    });
                    tableHtml += '</tr>';
                });
                tableHtml += '</tbody></table>';
                html.push(tableHtml);
                continue;
            }

            // 无序列表（含任务列表）
            if (/^\s*[-*+]\s+/.test(line)) {
                const items = [];
                while (i < lines.length && /^\s*[-*+]\s+/.test(lines[i])) {
                    const body = lines[i].replace(/^\s*[-*+]\s+/, '');
                    const taskMatch = body.match(/^\[(x|X| )\]\s+(.*)$/);
                    if (taskMatch) {
                        const checked = taskMatch[1].toLowerCase() === 'x' ? ' checked' : '';
                        items.push('<li><input type="checkbox" disabled' + checked + '>' + parseInlineFallback(taskMatch[2]) + '</li>');
                    } else {
                        items.push('<li>' + parseInlineFallback(body) + '</li>');
                    }
                    i++;
                }
                html.push('<ul>' + items.join('') + '</ul>');
                continue;
            }

            // 有序列表
            if (/^\s*\d+\.\s+/.test(line)) {
                const items = [];
                while (i < lines.length && /^\s*\d+\.\s+/.test(lines[i])) {
                    const body = lines[i].replace(/^\s*\d+\.\s+/, '');
                    items.push('<li>' + parseInlineFallback(body) + '</li>');
                    i++;
                }
                html.push('<ol>' + items.join('') + '</ol>');
                continue;
            }

            // 普通段落
            const paraLines = [];
            while (
                i < lines.length &&
                !/^\s*$/.test(lines[i]) &&
                !/^```/.test(lines[i]) &&
                !/^#{1,6}\s+/.test(lines[i]) &&
                !/^\s*>\s?/.test(lines[i]) &&
                !/^\s*[-*+]\s+/.test(lines[i]) &&
                !/^\s*\d+\.\s+/.test(lines[i]) &&
                !/^\s*([-*_])\s*\1\s*\1[\s\1]*$/.test(lines[i])
            ) {
                paraLines.push(lines[i]);
                i++;
            }
            html.push('<p>' + paraLines.map(parseInlineFallback).join('<br>') + '</p>');
        }

        return html.join('\n');
    }

    /** 将 Markdown 转为原始 HTML（优先使用 Marked，离线则自动走降级引擎） */
    function toRawHtml(markdown) {
        const src = String(markdown || '');
        if (!src.trim()) {
            return '';
        }
        if (global.marked && typeof global.marked.parse === 'function') {
            try {
                return global.marked.parse(src, {
                    gfm: true,
                    breaks: true
                });
            } catch (e) {
                // Marked 异常时平滑降级
            }
        }
        return parseMarkdownFallback(src);
    }

    /* ==================== 安全消毒（防 XSS） ==================== */

    /** 兜底 DOM 白名单清洗器（仅在浏览器无原生 Sanitizer 且未加载 DOMPurify 时启用） */
    function fallbackSanitizeToFragment(rawHtml) {
        const parser = new DOMParser();
        const doc = parser.parseFromString(rawHtml, 'text/html');
        const fragment = document.createDocumentFragment();

        function cleanNode(node) {
            if (node.nodeType === Node.TEXT_NODE) {
                return document.createTextNode(node.nodeValue || '');
            }
            if (node.nodeType !== Node.ELEMENT_NODE) {
                return null;
            }
            const tag = node.tagName.toLowerCase();
            if (!ALLOWED_TAG_SET.has(tag)) {
                return null;
            }
            const cleanEl = document.createElement(tag);
            for (let i = 0; i < node.attributes.length; i++) {
                const attr = node.attributes[i];
                const name = attr.name.toLowerCase();
                if (!ALLOWED_ATTR_SET.has(name) || name.startsWith('on')) {
                    continue;
                }
                if (name === 'href' && !isSafeUrl(attr.value, true)) {
                    continue;
                }
                if (name === 'src' && !isSafeUrl(attr.value, true)) {
                    continue;
                }
                if (tag === 'input' && name === 'type' && attr.value.toLowerCase() !== 'checkbox') {
                    continue;
                }
                cleanEl.setAttribute(name, attr.value);
            }
            if (tag === 'input') {
                cleanEl.setAttribute('type', 'checkbox');
                cleanEl.setAttribute('disabled', '');
            }
            node.childNodes.forEach(function (child) {
                const cleaned = cleanNode(child);
                if (cleaned) {
                    cleanEl.appendChild(cleaned);
                }
            });
            return cleanEl;
        }

        doc.body.childNodes.forEach(function (child) {
            const cleaned = cleanNode(child);
            if (cleaned) {
                fragment.appendChild(cleaned);
            }
        });
        return fragment;
    }

    /**
     * 安全写入消毒后的 HTML 到容器
     * 优先使用原生 Sanitizer API (Element.prototype.setHTML)，
     * 不支持时优先走 DOMPurify，再回退到内置 DOMParser 白名单清洗器。
     */
    function safeRenderHtml(container, rawHtml) {
        if (!container) {
            return;
        }
        if ('setHTML' in Element.prototype) {
            try {
                container.setHTML(rawHtml, {
                    sanitizer: {
                        elements: ALLOWED_TAGS,
                        attributes: ALLOWED_ATTRS
                    }
                });
                return;
            } catch (e) {
                // 个别实验版本配置签名差异时走安全降级
            }
        }
        if (global.DOMPurify && typeof global.DOMPurify.sanitize === 'function') {
            container.innerHTML = global.DOMPurify.sanitize(rawHtml, {
                ALLOWED_TAGS: ALLOWED_TAGS.concat(['#text']),
                ALLOWED_ATTR: ALLOWED_ATTRS,
                ALLOW_ARIA_ATTR: false,
                ALLOW_DATA_ATTR: false,
                KEEP_CONTENT: false
            });
            return;
        }
        container.replaceChildren(fallbackSanitizeToFragment(rawHtml));
    }

    /* ==================== 渲染后增强（代码高亮、复制、表格包裹、外链安全） ==================== */

    function enhanceRenderedContent(container, options) {
        const opts = options || {};

        // 1. 外链安全属性
        container.querySelectorAll('a[href]').forEach(function (a) {
            const href = a.getAttribute('href') || '';
            if (!isSafeUrl(href, true)) {
                a.removeAttribute('href');
                return;
            }
            if (/^https?:\/\//i.test(href)) {
                a.setAttribute('target', '_blank');
                a.setAttribute('rel', 'noopener noreferrer');
            }
        });

        // 2. 表格横向滚动容器
        container.querySelectorAll('table').forEach(function (table) {
            if (table.parentElement && table.parentElement.classList.contains('table-wrap')) {
                return;
            }
            const wrap = document.createElement('div');
            wrap.className = 'table-wrap';
            table.parentNode.insertBefore(wrap, table);
            wrap.appendChild(table);
        });

        // 3. 标题生成稳定锚点 id（供详情页目录使用）
        const slugCount = {};
        container.querySelectorAll('h1, h2, h3').forEach(function (heading, index) {
            const base = (heading.textContent || 'section')
                .trim()
                .toLowerCase()
                .replace(/[^\w\u4e00-\u9fa5-]+/g, '-')
                .replace(/^-+|-+$/g, '') || ('heading-' + (index + 1));
            const count = slugCount[base] || 0;
            slugCount[base] = count + 1;
            heading.id = count === 0 ? 'sec-' + base : 'sec-' + base + '-' + count;
        });

        // 4. 代码块高亮与头部复制栏
        container.querySelectorAll('pre').forEach(function (pre) {
            if (pre.parentElement && pre.parentElement.classList.contains('code-block')) {
                return;
            }
            const codeEl = pre.querySelector('code');
            let lang = '';
            if (codeEl) {
                const match = (codeEl.className || '').match(/language-([\w+-]+)/);
                if (match) {
                    lang = match[1];
                }
                if (global.hljs && typeof global.hljs.highlightElement === 'function') {
                    try {
                        global.hljs.highlightElement(codeEl);
                    } catch (e) {
                        // 忽略未知语言高亮失败
                    }
                }
            }

            if (opts.decorateCode !== false) {
                const wrapper = document.createElement('div');
                wrapper.className = 'code-block';

                const header = document.createElement('div');
                header.className = 'code-block-header';

                const headerLeft = document.createElement('div');
                headerLeft.className = 'code-header-left';

                const dots = document.createElement('span');
                dots.className = 'code-dots';
                dots.setAttribute('aria-hidden', 'true');
                dots.innerHTML = '<span></span><span></span><span></span>';

                const langSpan = document.createElement('span');
                langSpan.className = 'code-lang';
                langSpan.textContent = lang || 'code';

                headerLeft.appendChild(dots);
                headerLeft.appendChild(langSpan);

                const copyBtn = document.createElement('button');
                copyBtn.type = 'button';
                copyBtn.className = 'code-copy-btn';
                copyBtn.textContent = '复制';
                copyBtn.addEventListener('click', async function () {
                    const text = codeEl ? codeEl.textContent : pre.textContent;
                    try {
                        await navigator.clipboard.writeText(text || '');
                        copyBtn.textContent = '已复制 ✓';
                        copyBtn.classList.add('is-copied');
                    } catch (e) {
                        copyBtn.textContent = '复制失败';
                        copyBtn.classList.remove('is-copied');
                    }
                    setTimeout(function () {
                        copyBtn.textContent = '复制';
                        copyBtn.classList.remove('is-copied');
                    }, 1600);
                });

                header.appendChild(headerLeft);
                header.appendChild(copyBtn);
                pre.parentNode.insertBefore(wrapper, pre);
                wrapper.appendChild(header);
                wrapper.appendChild(pre);
            }
        });
    }

    /** 一步渲染 Markdown 到目标元素 */
    function renderInto(container, markdown, options) {
        if (!container) {
            return;
        }
        const rawHtml = toRawHtml(markdown);
        safeRenderHtml(container, rawHtml);
        enhanceRenderedContent(container, options);
    }

    /** 提取纯文本摘要（用于列表页卡片，清除 Markdown 语法符号） */
    function stripMarkdown(markdown) {
        if (!markdown) {
            return '';
        }
        return String(markdown)
            .replace(/```[\s\S]*?```/g, ' [代码片段] ')
            .replace(/`([^`]+)`/g, '$1')
            .replace(/!\[([^\]]*)\]\([^)]+\)/g, '$1')
            .replace(/\[([^\]]+)\]\([^)]+\)/g, '$1')
            .replace(/^#{1,6}\s+/gm, '')
            .replace(/^\s*>\s?/gm, '')
            .replace(/^\s*[-*+]\s+(\[[ xX]\]\s+)?/gm, '')
            .replace(/^\s*\d+\.\s+/gm, '')
            .replace(/[*_~]+/g, '')
            .replace(/\|/g, ' ')
            .replace(/\s+/g, ' ')
            .trim();
    }

    /** 统计中英文字数并估算阅读时长 */
    function getStats(markdown) {
        const plain = stripMarkdown(markdown);
        const cjkMatches = plain.match(/[\u4e00-\u9fa5]/g) || [];
        const wordMatches = plain.replace(/[\u4e00-\u9fa5]/g, ' ').match(/[A-Za-z0-9_]+/g) || [];
        const chars = cjkMatches.length + wordMatches.length;
        const minutes = Math.max(1, Math.ceil(chars / 320));
        return { chars: chars, minutes: minutes };
    }

    /** 从渲染好的容器中提取目录项（H1-H3） */
    function extractToc(container) {
        if (!container) {
            return [];
        }
        const nodes = container.querySelectorAll('h1, h2, h3');
        const list = [];
        nodes.forEach(function (el) {
            if (!el.id || !el.textContent.trim()) {
                return;
            }
            list.push({
                id: el.id,
                level: Number(el.tagName.slice(1)),
                text: el.textContent.trim()
            });
        });
        return list;
    }

    global.MdEngine = {
        renderInto: renderInto,
        stripMarkdown: stripMarkdown,
        getStats: getStats,
        extractToc: extractToc
    };
})(window);
