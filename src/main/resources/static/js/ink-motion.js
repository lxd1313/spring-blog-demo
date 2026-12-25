/**
 * 墨迹博客 · 全屏彩墨粒子引擎与交互微动效工具集
 *
 * 参考 Spring Book 彩墨粒子流美学并针对博客阅读/写作场景定制：
 * 1. hero 模式（登录/注册页）：纯白画布 480 彩墨笔触，围绕右侧标语区自然留白；
 * 2. subtle 模式（文章档案/个人中心）：低密度 240 柔透笔触，衬托磨砂宣纸卡片；
 * 3. reading 模式（文章详情页）：静谧 160 笔触，自动避让正中文章阅读纸面；
 * 4. 鼠标阻尼视差 + 220px 拨动涟漪 + 空白处轻盈点击墨波 + 跨页记忆暂停/播放开关；
 * 5. 内置分段滑块、交错入场、TOC 流体竖条、错误轻震与数字递变动效工具。
 */
(function (global) {
    'use strict';

    const MOTION_STORAGE_KEY = 'moji_ink_motion_paused';
    const PALETTE = [
        '#eca31b',
        '#ffb526',
        '#ee7046',
        '#e74e68',
        '#8e57ae',
        '#6556d7',
        '#476cec',
        '#4287ef'
    ];

    const reducedQuery = window.matchMedia
        ? window.matchMedia('(prefers-reduced-motion: reduce)')
        : { matches: false, addEventListener: function () {} };

    function isReducedMotion() {
        return !!reducedQuery.matches;
    }

    function readPausedPreference() {
        try {
            return localStorage.getItem(MOTION_STORAGE_KEY) === '1';
        } catch (e) {
            return false;
        }
    }

    function savePausedPreference(paused) {
        try {
            localStorage.setItem(MOTION_STORAGE_KEY, paused ? '1' : '0');
        } catch (e) {
            // 隐私模式下静默忽略
        }
    }

    /* ======================================================================
       1. 全屏彩墨粒子画布引擎
       ====================================================================== */
    function initInkBackdrop() {
        const canvas = document.getElementById('inkField');
        if (!canvas) {
            return;
        }
        const ctx = canvas.getContext('2d');
        if (!ctx) {
            return;
        }

        const backdrop = canvas.parentElement;
        const toggle = document.getElementById('motionToggle');
        const compactQuery = window.matchMedia('(max-width: 760px)');
        const mode = (document.body.dataset.motionMode || 'hero').toLowerCase();
        const isHero = mode === 'hero';
        const isReading = mode === 'reading';
        const isSubtle = !isHero;

        let width = 0;
        let height = 0;
        let marks = [];
        let ripples = [];
        let frame = 0;
        let last = 0;
        let elapsed = 0;
        let introProgress = isReducedMotion() ? 1 : 0;
        let paused = readPausedPreference();
        let visible = true;

        let aimX = 0;
        let aimY = 0;
        let shiftX = 0;
        let shiftY = 0;
        let mouseX = 0;
        let mouseY = 0;
        let prevMouseX = null;
        let prevMouseY = null;
        let hasMouse = false;
        let energy = 0;

        function getLockupEl() {
            return document.querySelector('.ink-lockup');
        }

        function getReadingClearanceRect() {
            if (!isReading) {
                return null;
            }
            const sheet = document.querySelector('.article-sheet');
            if (!sheet) {
                return null;
            }
            const rect = sheet.getBoundingClientRect();
            if (rect.width <= 0 || rect.height <= 0) {
                return null;
            }
            return rect;
        }

        function resize() {
            width = backdrop.clientWidth || window.innerWidth;
            height = backdrop.clientHeight || window.innerHeight;
            const scale = Math.min(window.devicePixelRatio || 1, 2);
            canvas.width = Math.round(width * scale);
            canvas.height = Math.round(height * scale);
            ctx.setTransform(scale, 0, 0, scale, 0, 0);

            // 固定确定性种子，确保缩放窗口或暂停重绘时分布一致不跳变
            let seed = isHero ? 713 : (isReading ? 947 : 829);
            function random() {
                seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
                return seed / 4294967296;
            }

            let count;
            if (isHero) {
                count = compactQuery.matches ? 150 : 480;
            } else if (isReading) {
                count = compactQuery.matches ? 56 : 168;
            } else {
                count = compactQuery.matches ? 86 : 248;
            }

            const speedBase = isHero ? 0.022 : (isReading ? 0.014 : 0.017);
            const speedSpan = isHero ? 0.028 : (isReading ? 0.018 : 0.021);

            marks = Array.from({ length: count }, function () {
                return {
                    angle: random() * 2 * Math.PI,
                    depth: random(),
                    speed: speedBase + random() * speedSpan,
                    weight: random(),
                    tint: random(),
                    curl: random() - 0.5
                };
            });

            draw();
            backdrop.classList.add('is-ready');
        }

        function draw() {
            ctx.clearRect(0, 0, width, height);
            ctx.lineCap = 'round';

            let centerX = width * 0.5;
            let centerY = height * 0.5;
            let hasLockup = false;

            const lockup = getLockupEl();
            if (lockup) {
                const rect = lockup.getBoundingClientRect();
                if (rect.width > 0 && rect.height > 0) {
                    centerX = rect.left + rect.width * 0.5;
                    centerY = rect.top + rect.height * 0.5;
                    hasLockup = true;
                }
            }

            const readingRect = getReadingClearanceRect();
            const spread = Math.max(width, height);
            const rippleRadius = isHero ? 225 : 200;
            const alphaFactor = isHero ? 1 : (isReading ? 0.42 : 0.52);
            const bloomScale = 0.86 + 0.14 * introProgress;
            const bloomAlpha = 0.25 + 0.75 * introProgress;

            for (let i = 0; i < marks.length; i++) {
                const m = marks[i];
                const p = (m.depth + elapsed * m.speed) % 1;
                const a = m.angle + 0.24 * Math.sin(p * 3 + m.angle) + m.curl * p * 0.36;
                const dx = Math.cos(a);
                const dy = Math.sin(a);
                const r = (0.08 + p * 0.72) * bloomScale;
                const parallax = 0.45 + p * 1.15;

                let x = centerX + dx * spread * r + shiftX * parallax;
                let y = centerY + dy * spread * r + shiftY * parallax;

                // 鼠标 220px 范围内柔和拨动涟漪
                if (hasMouse && !isReducedMotion()) {
                    const mx = x - mouseX;
                    const my = y - mouseY;
                    const dist = Math.hypot(mx, my);
                    if (dist > 0.5 && dist < rippleRadius) {
                        const ratio = 1 - dist / rippleRadius;
                        const basePush = isHero ? 18 : 10;
                        const energyPush = isHero ? 30 : 18;
                        const push = ratio * ratio * (basePush + energyPush * energy);
                        x += (mx / dist) * push;
                        y += (my / dist) * push;
                    }
                }

                // 空白处轻盈点击墨波物理推力
                if (ripples.length > 0 && !isReducedMotion()) {
                    for (let j = 0; j < ripples.length; j++) {
                        const rp = ripples[j];
                        const rx = x - rp.x;
                        const ry = y - rp.y;
                        const dist = Math.hypot(rx, ry);
                        const band = Math.abs(dist - rp.radius);
                        if (dist > 1 && band < 95) {
                            const wave = Math.cos((band / 95) * (Math.PI * 0.5));
                            const force = wave * wave * (1 - rp.life) * (isHero ? 22 : 14);
                            x += (rx / dist) * force;
                            y += (ry / dist) * force;
                        }
                    }
                }

                // 视口裁剪提速
                if (x < -28 || x > width + 28 || y < -28 || y > height + 28) {
                    continue;
                }

                let clearance = 1;
                if (hasLockup) {
                    const rx = Math.max(width * 0.21, 180);
                    const ry = Math.max(height * 0.16, 110);
                    clearance = Math.min(
                        1,
                        Math.max(0, (Math.hypot((x - centerX) / rx, (y - centerY) / ry) - 0.68) * 2)
                    );
                } else if (readingRect) {
                    // 阅读模式在正文纸面内侧柔和淡化，留白边缘保持灵动
                    const pad = 18;
                    if (
                        x > readingRect.left + pad &&
                        x < readingRect.right - pad &&
                        y > readingRect.top + pad &&
                        y < readingRect.bottom - pad
                    ) {
                        clearance = 0.14;
                    }
                }

                const alpha = Math.min(1, p * 7, (1 - p) * 7)
                    * clearance
                    * (0.55 + 0.45 * m.weight)
                    * alphaFactor
                    * bloomAlpha;

                if (alpha <= 0.01) {
                    continue;
                }

                ctx.globalAlpha = alpha;
                const colorIdx = Math.max(
                    0,
                    Math.min(7, Math.round(3.5 + dx * 2.85 + (m.tint - 0.5) * 3))
                );
                ctx.strokeStyle = PALETTE[colorIdx];

                const boost = 1 + energy * (isHero ? 0.85 : 0.42);
                const baseLen = isHero
                    ? (compactQuery.matches ? 3.4 : 7.4)
                    : (compactQuery.matches ? 2.4 : 5.4);
                const length = baseLen * (0.35 + p) * (0.55 + m.weight) * boost;

                ctx.lineWidth = (compactQuery.matches ? 1.1 : (isSubtle ? 1.3 : 1.7))
                    + m.weight * (compactQuery.matches ? 1.4 : (isSubtle ? 1.9 : 2.9));

                ctx.beginPath();
                ctx.moveTo(x, y);
                ctx.lineTo(x + dx * length, y + dy * length);
                ctx.stroke();
            }

            ctx.globalAlpha = 1;
        }

        function tick(now) {
            const dt = last ? Math.min(now - last, 64) / 1000 : 0;
            last = now;

            if (introProgress < 1) {
                introProgress = Math.min(1, introProgress + dt / 0.68);
                // 平滑指数收尾
                if (introProgress > 0.995) {
                    introProgress = 1;
                }
            }

            elapsed += dt * (1 + energy * (isHero ? 1.45 : 0.85));
            shiftX += (aimX - shiftX) * 0.11;
            shiftY += (aimY - shiftY) * 0.11;
            energy *= 0.92;
            if (energy < 0.002) {
                energy = 0;
            }

            // 更新点击墨波
            if (ripples.length > 0) {
                for (let i = ripples.length - 1; i >= 0; i--) {
                    const rp = ripples[i];
                    rp.life += dt / 0.85;
                    rp.radius += dt * (isHero ? 360 : 280);
                    if (rp.life >= 1) {
                        ripples.splice(i, 1);
                    }
                }
            }

            draw();
            frame = requestAnimationFrame(tick);
        }

        function sync() {
            cancelAnimationFrame(frame);
            last = 0;
            const reduced = isReducedMotion();

            if (toggle) {
                toggle.hidden = reduced;
                toggle.toggleAttribute('data-paused', paused);
                toggle.setAttribute('aria-pressed', String(paused));
                toggle.textContent = paused ? '播放动效' : '暂停动效';
                toggle.title = paused ? '恢复背景彩墨流动效果' : '暂停背景彩墨流动效果';
            }

            if (reduced) {
                introProgress = 1;
                shiftX = 0;
                shiftY = 0;
                energy = 0;
                ripples = [];
                draw();
            } else if (!paused && visible && !document.hidden) {
                frame = requestAnimationFrame(tick);
            } else {
                introProgress = 1;
                draw();
            }
        }

        window.addEventListener('pointermove', function (event) {
            if (event.pointerType !== 'mouse' || isReducedMotion() || paused) {
                return;
            }
            mouseX = event.clientX;
            mouseY = event.clientY;
            hasMouse = true;

            if (prevMouseX !== null && prevMouseY !== null) {
                const delta = Math.hypot(mouseX - prevMouseX, mouseY - prevMouseY);
                energy = Math.min(1, energy + delta / 140);
            }
            prevMouseX = mouseX;
            prevMouseY = mouseY;

            aimX = (event.clientX / window.innerWidth - 0.5) * (isHero ? 120 : 68);
            aimY = (event.clientY / window.innerHeight - 0.5) * (isHero ? 95 : 52);
        }, { passive: true });

        window.addEventListener('pointerleave', function () {
            aimX = 0;
            aimY = 0;
            hasMouse = false;
            prevMouseX = null;
            prevMouseY = null;
        });

        // 在非交互空白处点击释放柔和物理墨波
        window.addEventListener('pointerdown', function (event) {
            if (event.button !== 0 || isReducedMotion() || paused) {
                return;
            }
            const target = event.target;
            if (target && target.closest && target.closest('button, a, input, textarea, select, label, summary, dialog')) {
                return;
            }
            ripples.push({
                x: event.clientX,
                y: event.clientY,
                radius: 14,
                life: 0
            });
            if (ripples.length > 2) {
                ripples.shift();
            }
            energy = Math.min(1, energy + 0.35);
        }, { passive: true });

        if (toggle) {
            toggle.addEventListener('click', function () {
                paused = !paused;
                savePausedPreference(paused);
                sync();
            });
        }

        if (reducedQuery.addEventListener) {
            reducedQuery.addEventListener('change', sync);
        }
        document.addEventListener('visibilitychange', sync);

        if ('ResizeObserver' in window) {
            new ResizeObserver(resize).observe(backdrop);
        } else {
            window.addEventListener('resize', resize, { passive: true });
        }

        if ('IntersectionObserver' in window) {
            new IntersectionObserver(function (entries) {
                visible = entries[0] ? entries[0].isIntersecting : true;
                sync();
            }).observe(backdrop);
        }

        resize();
        sync();
    }

    /* ======================================================================
       2. 分段切换控件物理滑块（Sliding Pill）
       ====================================================================== */
    function bindSegmentedSlider(container) {
        if (!container || container.dataset.sliderBound === '1') {
            return null;
        }
        container.dataset.sliderBound = '1';
        container.classList.add('has-slider');

        const thumb = document.createElement('span');
        thumb.className = 'segmented-thumb';
        thumb.setAttribute('aria-hidden', 'true');
        container.insertBefore(thumb, container.firstChild);

        function update(immediate) {
            const active = container.querySelector(
                '.segmented-item[aria-pressed="true"], .segmented-item[aria-selected="true"]'
            );
            if (!active || active.offsetWidth === 0) {
                return;
            }
            if (immediate) {
                thumb.style.transition = 'none';
            }
            container.style.setProperty('--thumb-x', active.offsetLeft + 'px');
            container.style.setProperty('--thumb-w', active.offsetWidth + 'px');
            container.classList.add('is-slider-ready');
            if (immediate) {
                // 强制回流后恢复过渡
                void thumb.offsetWidth;
                thumb.style.transition = '';
            }
        }

        // 监听属性变化（程序化切换 aria-pressed / aria-selected 也能自动跟随）
        if ('MutationObserver' in window) {
            const mo = new MutationObserver(function () {
                requestAnimationFrame(function () {
                    update(false);
                });
            });
            mo.observe(container, {
                subtree: true,
                attributes: true,
                attributeFilter: ['aria-pressed', 'aria-selected']
            });
        }

        if ('ResizeObserver' in window) {
            new ResizeObserver(function () {
                update(true);
            }).observe(container);
        } else {
            window.addEventListener('resize', function () {
                update(true);
            }, { passive: true });
        }

        requestAnimationFrame(function () {
            update(true);
        });

        return { update: update };
    }

    function initAllSegmentedSliders() {
        document.querySelectorAll('.segmented').forEach(function (el) {
            bindSegmentedSlider(el);
        });
    }

    /* ======================================================================
       3. 交错浮现编排（严格封顶总延迟，避免拖慢阅读）
       ====================================================================== */
    function revealStagger(root, selector, options) {
        if (!root || isReducedMotion()) {
            return;
        }
        const opts = options || {};
        const step = opts.step || 40;
        const maxDelay = opts.maxDelay || 220;
        const baseDelay = opts.baseDelay || 0;
        const nodes = selector ? root.querySelectorAll(selector) : [root];

        nodes.forEach(function (el, index) {
            const delay = Math.min(maxDelay, baseDelay + index * step);
            el.style.setProperty('--ink-delay', delay + 'ms');
            el.classList.remove('ink-reveal');
            void el.offsetWidth;
            el.classList.add('ink-reveal');
        });
    }

    /* ======================================================================
       4. 章节目录 TOC 流体滑动朱砂竖条
       ====================================================================== */
    function bindTocIndicator(tocList) {
        if (!tocList) {
            return { update: function () {} };
        }
        tocList.classList.add('has-indicator');
        let indicator = tocList.querySelector('.toc-indicator');
        if (!indicator) {
            indicator = document.createElement('span');
            indicator.className = 'toc-indicator';
            indicator.setAttribute('aria-hidden', 'true');
            tocList.appendChild(indicator);
        }

        function update() {
            const active = tocList.querySelector('.toc-link.is-active');
            if (!active) {
                indicator.style.opacity = '0';
                return;
            }
            const top = active.offsetTop + 4;
            const height = Math.max(14, active.offsetHeight - 8);
            indicator.style.opacity = '1';
            indicator.style.height = height + 'px';
            indicator.style.transform = 'translate3d(0, ' + top + 'px, 0)';
        }

        requestAnimationFrame(update);
        return { update: update };
    }

    /* ======================================================================
       5. 交互轻反馈：表单轻震、面板切换与数字指数跳动
       ====================================================================== */
    function shake(el) {
        if (!el || isReducedMotion()) {
            return;
        }
        el.classList.remove('ink-shake');
        void el.offsetWidth;
        el.classList.add('ink-shake');
        el.addEventListener('animationend', function () {
            el.classList.remove('ink-shake');
        }, { once: true });
    }

    function swapPanel(el) {
        if (!el || isReducedMotion()) {
            return;
        }
        el.classList.remove('ink-panel-swap');
        void el.offsetWidth;
        el.classList.add('ink-panel-swap');
    }

    function animateCount(el, targetValue, duration) {
        if (!el) {
            return;
        }
        const target = Math.max(0, Math.round(Number(targetValue) || 0));
        if (isReducedMotion() || target === 0) {
            el.textContent = String(target);
            return;
        }
        const dur = duration || 380;
        const startTime = performance.now();

        function step(now) {
            const progress = Math.min(1, (now - startTime) / dur);
            const eased = 1 - Math.pow(1 - progress, 3);
            el.textContent = String(Math.round(target * eased));
            if (progress < 1) {
                requestAnimationFrame(step);
            } else {
                el.textContent = String(target);
            }
        }
        requestAnimationFrame(step);
    }

    /* ======================================================================
       自动初始化
       ====================================================================== */
    function boot() {
        initInkBackdrop();
        initAllSegmentedSliders();
        if (global.Api && typeof global.Api.initSpotlight === 'function') {
            global.Api.initSpotlight();
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', boot);
    } else {
        boot();
    }

    global.InkMotion = {
        bindSegmentedSlider: bindSegmentedSlider,
        revealStagger: revealStagger,
        bindTocIndicator: bindTocIndicator,
        shake: shake,
        swapPanel: swapPanel,
        animateCount: animateCount,
        isReducedMotion: isReducedMotion
    };
})(window);
