/**
 * 安全 Markdown 渲染模块（零外部依赖、强防 XSS）
 *
 * 核心安全策略：
 * 1. 先对整篇原文执行 HTML 实体转义（& < > " '），彻底阻断原始 HTML 标签与事件属性注入。
 * 2. 仅生成受控白名单标签：h1~h6、p、br、strong、em、code、pre、blockquote、ul、ol、li、hr、a、span。
 * 3. 链接 [text](url) 严格校验协议，仅放行 http:// 与 https://，拒绝 javascript:、data: 等危险协议，
 *    且所有外链强制附加 target="_blank" rel="noopener noreferrer"。
 */
(function (globalScope) {
    'use strict';

    /**
     * 对字符串进行完整 HTML 实体转义，防止 XSS 注入
     *
     * @param {string} text 待转义原始文本
     * @returns {string} 转义后的安全字符串
     */
    function escapeHtml(text) {
        if (text === null || text === undefined) {
            return '';
        }
        return String(text)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    /**
     * 校验链接 URL 是否为安全的 http:// 或 https:// 协议
     * 说明：入参可能经过 escapeHtml（其中 & 被转义为 &amp;），需先检测控制字符和危险字符
     *
     * @param {string} escapedUrl 已做 HTML 转义的链接地址
     * @returns {boolean} 合法安全返回 true，否则返回 false
     */
    function isSafeUrl(escapedUrl) {
        if (typeof escapedUrl !== 'string') {
            return false;
        }
        const trimmed = escapedUrl.trim();
        if (!trimmed) {
            return false;
        }
        // 拒绝包含引号、尖括号实体或空白控制字符的地址，防止属性逃逸
        if (/[\s\u0000-\u001F\u007F]|&quot;|&#39;|&lt;|&gt;/i.test(trimmed)) {
            return false;
        }
        // 还原 &amp; 用于协议判断（绝不还原尖括号与引号）
        const normalized = trimmed.replace(/&amp;/g, '&');
        return /^https?:\/\/[^\s"'<>]+$/i.test(normalized);
    }

    /**
     * 净化代码块语言标识，仅保留安全的字母数字及常见符号
     *
     * @param {string} lang 代码块标注的语言名
     * @returns {string} 净化后的语言标识
     */
    function sanitizeLang(lang) {
        if (!lang) {
            return '';
        }
        return String(lang).trim().replace(/[^a-zA-Z0-9_+#.-]/g, '').slice(0, 32);
    }

    /**
     * 解析行内格式（粗斜体、粗体、斜体），不包含行内代码与链接
     *
     * @param {string} text 已经过 HTML 转义的行内文本
     * @returns {string} 解析后的行内 HTML
     */
    function parseEmphasis(text) {
        let html = text;
        // 粗斜体 ***text***
        html = html.replace(/\*\*\*([^\s*](?:.*?[^\s*])?)\*\*\*/g, '<strong><em>$1</em></strong>');
        // 粗体 **text**
        html = html.replace(/\*\*([^\s*](?:.*?[^\s*])?)\*\*/g, '<strong>$1</strong>');
        // 粗体 __text__（限定前后非字母数字，避免误伤下划线命名变量）
        html = html.replace(/(^|[^a-zA-Z0-9_])__([^\s_](?:.*?[^\s_])?)__(?=$|[^a-zA-Z0-9_])/g, '$1<strong>$2</strong>');
        // 斜体 *text*
        html = html.replace(/(^|[^*])\*([^\s*](?:[^*]*?[^\s*])?)\*(?!\*)/g, '$1<em>$2</em>');
        // 斜体 _text_（限定单词边界，避免误伤 user_name 等标识符）
        html = html.replace(/(^|[^a-zA-Z0-9_])_([^\s_](?:[^_]*?[^\s_])?)_(?=$|[^a-zA-Z0-9_])/g, '$1<em>$2</em>');
        return html;
    }

    /**
     * 解析单行内的所有行内 Markdown 语法：行内代码、链接、粗体、斜体
     *
     * @param {string} escapedLine 已经过全量 HTML 实体转义的单行文本
     * @returns {string} 安全渲染后的行内 HTML
     */
    function parseInline(escapedLine) {
        if (!escapedLine) {
            return '';
        }

        // 1. 提取行内代码 `code` 并用占位符保护，避免代码内部符号被二次解析
        const inlineCodeTokens = [];
        let working = escapedLine.replace(/`([^`\n]+)`/g, function (_, codeContent) {
            const token = '\u0000MDINLINECODE' + inlineCodeTokens.length + '\u0000';
            inlineCodeTokens.push('<code class="md-inline-code">' + codeContent + '</code>');
            return token;
        });

        // 2. 提取 Markdown 链接 [text](url) 并校验协议，使用占位符保护防止 URL 中的下划线等被斜体解析
        const linkTokens = [];
        working = working.replace(/\[([^\]]+)\]\(([^)]+)\)/g, function (_, linkText, linkUrl) {
            const token = '\u0000MDLINK' + linkTokens.length + '\u0000';
            const cleanUrl = linkUrl.trim();
            const renderedLabel = parseEmphasis(linkText);

            if (isSafeUrl(cleanUrl)) {
                linkTokens.push(
                    '<a class="md-link" href="' + cleanUrl +
                    '" target="_blank" rel="noopener noreferrer">' +
                    renderedLabel + '</a>'
                );
            } else {
                // 拦截危险协议（如 javascript:、data:、vbscript:），安全降级为纯文本
                linkTokens.push(
                    '<span class="md-unsafe-link" title="已拦截不安全链接">' +
                    renderedLabel + '</span>'
                );
            }
            return token;
        });

        // 3. 解析剩余普通文本中的粗体与斜体
        working = parseEmphasis(working);

        // 4. 还原链接与行内代码占位符
        working = working.replace(/\u0000MDLINK(\d+)\u0000/g, function (_, index) {
            return linkTokens[Number(index)] || '';
        });
        working = working.replace(/\u0000MDINLINECODE(\d+)\u0000/g, function (_, index) {
            return inlineCodeTokens[Number(index)] || '';
        });

        return working;
    }

    /**
     * 将已转义并剥离围栏代码块后的行数组解析为块级 HTML
     *
     * @param {string[]} lines 行数组
     * @param {string[]} codeBlocks 已预构建的围栏代码块 HTML 数组
     * @returns {string} 块级 HTML 字符串
     */
    function parseBlocks(lines, codeBlocks) {
        const output = [];
        let i = 0;

        while (i < lines.length) {
            const line = lines[i];
            const trimmed = line.trim();

            // 1. 空行跳过
            if (!trimmed) {
                i += 1;
                continue;
            }

            // 2. 围栏代码块占位符
            const codeBlockMatch = trimmed.match(/^\u0000MDCODEBLOCK(\d+)\u0000$/);
            if (codeBlockMatch) {
                output.push(codeBlocks[Number(codeBlockMatch[1])] || '');
                i += 1;
                continue;
            }

            // 3. 水平分割线（--- / *** / ___）
            if (/^(?:[-*_]\s*){3,}$/.test(trimmed)) {
                output.push('<hr class="md-hr">');
                i += 1;
                continue;
            }

            // 4. 一至六级标题（# ~ ######）
            const headingMatch = trimmed.match(/^(#{1,6})\s+(.+?)(?:\s+#+)?$/);
            if (headingMatch) {
                const level = headingMatch[1].length;
                output.push('<h' + level + '>' + parseInline(headingMatch[2]) + '</h' + level + '>');
                i += 1;
                continue;
            }

            // 5. 引用块（因已完成 HTML 转义，> 在此表现为 &gt;）
            if (/^&gt;(?:\s|$)/.test(trimmed)) {
                const quoteLines = [];
                while (i < lines.length && /^&gt;(?:\s|$)/.test(lines[i].trim())) {
                    quoteLines.push(lines[i].trim().replace(/^&gt;\s?/, ''));
                    i += 1;
                }
                const quoteInnerHtml = parseBlocks(quoteLines, codeBlocks);
                output.push('<blockquote class="md-blockquote">' + quoteInnerHtml + '</blockquote>');
                continue;
            }

            // 6. 无序列表（- / * / +）
            if (/^\s*[-*+]\s+(.+)$/.test(line)) {
                const items = [];
                while (i < lines.length) {
                    const ulMatch = lines[i].match(/^\s*[-*+]\s+(.+)$/);
                    if (!ulMatch) {
                        break;
                    }
                    items.push('<li>' + parseInline(ulMatch[1]) + '</li>');
                    i += 1;
                }
                output.push('<ul class="md-list">' + items.join('') + '</ul>');
                continue;
            }

            // 7. 有序列表（1. / 2. ...）
            if (/^\s*\d+\.\s+(.+)$/.test(line)) {
                const items = [];
                while (i < lines.length) {
                    const olMatch = lines[i].match(/^\s*\d+\.\s+(.+)$/);
                    if (!olMatch) {
                        break;
                    }
                    items.push('<li>' + parseInline(olMatch[1]) + '</li>');
                    i += 1;
                }
                output.push('<ol class="md-list">' + items.join('') + '</ol>');
                continue;
            }

            // 8. 普通段落（合并连续非特殊块行）
            const paragraphLines = [];
            while (i < lines.length) {
                const cur = lines[i];
                const curTrimmed = cur.trim();
                if (
                    !curTrimmed ||
                    /^\u0000MDCODEBLOCK\d+\u0000$/.test(curTrimmed) ||
                    /^(?:[-*_]\s*){3,}$/.test(curTrimmed) ||
                    /^#{1,6}\s+/.test(curTrimmed) ||
                    /^&gt;(?:\s|$)/.test(curTrimmed) ||
                    /^\s*[-*+]\s+/.test(cur) ||
                    /^\s*\d+\.\s+/.test(cur)
                ) {
                    break;
                }
                paragraphLines.push(parseInline(curTrimmed));
                i += 1;
            }
            output.push('<p>' + paragraphLines.join('<br>') + '</p>');
        }

        return output.join('\n');
    }

    /**
     * 安全渲染 Markdown 文本为可插入页面的 HTML 字符串
     *
     * @param {string} rawMarkdown 原始 Markdown 文本
     * @returns {string} 安全转义并解析后的 HTML 字符串
     */
    function render(rawMarkdown) {
        if (rawMarkdown === null || rawMarkdown === undefined) {
            return '';
        }

        // 第一步：规范换行并移除空字节（防止伪造内部占位符），随后对全文执行 HTML 实体转义
        const normalized = String(rawMarkdown)
            .replace(/\u0000/g, '')
            .replace(/\r\n?/g, '\n');
        const escapedAll = escapeHtml(normalized);

        // 第二步：先提取围栏代码块（```），防止代码块内部内容被其他 Markdown 规则误解析
        const rawLines = escapedAll.split('\n');
        const processedLines = [];
        const codeBlocks = [];
        let inFence = false;
        let fenceLang = '';
        let fenceBuffer = [];

        for (let i = 0; i < rawLines.length; i += 1) {
            const currentLine = rawLines[i];
            const fenceOpenMatch = currentLine.match(/^\s*```([a-zA-Z0-9_+#.-]*)\s*$/);

            if (!inFence && fenceOpenMatch) {
                inFence = true;
                fenceLang = sanitizeLang(fenceOpenMatch[1]);
                fenceBuffer = [];
                continue;
            }

            if (inFence && /^\s*```\s*$/.test(currentLine)) {
                const headerHtml = fenceLang
                    ? '<div class="md-code-header">' + fenceLang + '</div>'
                    : '';
                const langClass = fenceLang ? ' class="language-' + fenceLang + '"' : '';
                const blockHtml =
                    '<div class="md-code-wrap">' +
                    headerHtml +
                    '<pre class="md-code-block"><code' + langClass + '>' +
                    fenceBuffer.join('\n') +
                    '</code></pre></div>';
                const placeholder = '\u0000MDCODEBLOCK' + codeBlocks.length + '\u0000';
                codeBlocks.push(blockHtml);
                processedLines.push(placeholder);

                inFence = false;
                fenceLang = '';
                fenceBuffer = [];
                continue;
            }

            if (inFence) {
                fenceBuffer.push(currentLine);
            } else {
                processedLines.push(currentLine);
            }
        }

        // 兼容未闭合的围栏代码块
        if (inFence) {
            const headerHtml = fenceLang
                ? '<div class="md-code-header">' + fenceLang + '</div>'
                : '';
            const langClass = fenceLang ? ' class="language-' + fenceLang + '"' : '';
            const blockHtml =
                '<div class="md-code-wrap">' +
                headerHtml +
                '<pre class="md-code-block"><code' + langClass + '>' +
                fenceBuffer.join('\n') +
                '</code></pre></div>';
            const placeholder = '\u0000MDCODEBLOCK' + codeBlocks.length + '\u0000';
            codeBlocks.push(blockHtml);
            processedLines.push(placeholder);
        }

        // 第三步：按块级和行内语法完成最终渲染
        return parseBlocks(processedLines, codeBlocks);
    }

    const SafeMarkdown = {
        escapeHtml: escapeHtml,
        isSafeUrl: isSafeUrl,
        render: render
    };

    // 同时支持浏览器全局挂载与 Node.js 环境导入验证
    if (typeof module !== 'undefined' && module.exports) {
        module.exports = SafeMarkdown;
    }
    if (globalScope) {
        globalScope.SafeMarkdown = SafeMarkdown;
    }
})(typeof window !== 'undefined' ? window : globalThis);
