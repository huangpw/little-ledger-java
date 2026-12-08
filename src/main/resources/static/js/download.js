(function () {
    var initial = window.__DOWNLOAD_INITIAL_DATA__ || {};

    new Vue({
        el: '#app',
        data: function () {
            return {
                appName: initial.appName || '拾账记',
                slogan: initial.slogan || '轻盈、智能、可信赖的新一代多端记账与心愿管理桌面应用',
                version: initial.version || '1.0.1',
                releaseDate: initial.releaseDate || '2026-12-05',
                notes: Array.isArray(initial.notes) ? initial.notes : [],
                platforms: Array.isArray(initial.platforms) ? initial.platforms : [],
                latestApiUrl: initial.latestApiUrl || '/download/latest',
                theme: 'dark',
                activeNav: 'downloads',
                navClickLockUntil: 0,
                navScrollHandler: null,
                activeFilter: 'all',
                detectedKey: 'macos-arm64',
                tiltTransform: 'rotateY(0deg) rotateX(0deg)',
                toastMsg: '',
                toastVisible: false,
                toastTimer: null,
                tabs: [
                    { key: 'all', label: '全部平台' },
                    { key: 'desktop', label: '桌面端（Win / Mac）' },
                    { key: 'mobile', label: '移动端（iOS / 安卓）' }
                ],
                chartBars: [
                    { height: '46%', delay: '0.08s' },
                    { height: '68%', delay: '0.16s' },
                    { height: '54%', delay: '0.24s' },
                    { height: '86%', delay: '0.32s' },
                    { height: '72%', delay: '0.40s' },
                    { height: '94%', delay: '0.48s' }
                ],
                features: [
                    {
                        icon: '✦',
                        title: 'AI 识图记账 & 链接解析',
                        desc: '拍小票自动识别金额分类，粘贴电商商品链接一键解析封面与多平台比价。'
                    },
                    {
                        icon: '◈',
                        title: '个人 / 家庭多账本协同',
                        desc: '个人账本私密独立，家庭账本支持成员审批与角色权限管理，净资产实时汇总。'
                    },
                    {
                        icon: '⚡',
                        title: 'Tauri 2 极速轻量原生',
                        desc: '安装包不到 20MB、内存占用极低，原生跟随系统浅色/深色外观与无边框标题栏。'
                    },
                    {
                        icon: '↻',
                        title: '自动检查新版本升级',
                        desc: '客户端启动自动比对最新版本，支持弹窗展示更新日志并一键直达下载中心。'
                    },
                    {
                        icon: '★',
                        title: '心愿清单 & 心愿金库',
                        desc: '支持目标金额、优先级与储蓄计划管理，心愿金库存取自动同步达成进度。'
                    },
                    {
                        icon: '⇄',
                        title: '多账户资产与智能转账',
                        desc: '覆盖储蓄卡、信用账户、电子钱包与理财账户，账户互转与手续费自动结算。'
                    },
                    {
                        icon: '◔',
                        title: '多维图表与收支趋势洞察',
                        desc: '日/月收支曲线、分类占比与家庭成员排行一屏掌握，净资产变化清晰直观。'
                    },
                    {
                        icon: '◷',
                        title: '智能记账提醒与免打扰',
                        desc: '支持每日定时、周末轻量模式与休假免打扰，当日已记账自动跳过不打扰。'
                    }
                ]
            };
        },
        computed: {
            filteredPlatforms: function () {
                var self = this;
                if (self.activeFilter === 'all') {
                    return self.platforms;
                }
                return self.platforms.filter(function (pkg) {
                    var group = self.isMobilePlatform(pkg.key) ? 'mobile' : 'desktop';
                    return group === self.activeFilter;
                });
            },
            recommendedPlatform: function () {
                var self = this;
                for (var i = 0; i < self.platforms.length; i++) {
                    if (self.platforms[i].key === self.detectedKey) {
                        return self.platforms[i];
                    }
                }
                return self.platforms.length > 0 ? self.platforms[0] : null;
            },
            primaryDownloadUrl: function () {
                return (this.recommendedPlatform && this.recommendedPlatform.url) || '#downloads';
            },
            primaryDownloadLabel: function () {
                if (this.recommendedPlatform && this.recommendedPlatform.name) {
                    return '立即下载 ' + this.recommendedPlatform.name;
                }
                return '下载当前设备推荐版本';
            }
        },
        mounted: function () {
            this.initTheme();
            this.detectPlatform();
            this.initRevealObserver();
            this.initNavScrollSpy();
        },
        beforeDestroy: function () {
            if (this.toastTimer) {
                clearTimeout(this.toastTimer);
                this.toastTimer = null;
            }
            if (this.navScrollHandler) {
                window.removeEventListener('scroll', this.navScrollHandler);
                this.navScrollHandler = null;
            }
        },
        methods: {
            initTheme: function () {
                var saved = localStorage.getItem('ll-download-theme');
                if (saved === 'light' || saved === 'dark') {
                    this.theme = saved;
                } else if (window.matchMedia && window.matchMedia('(prefers-color-scheme: light)').matches) {
                    this.theme = 'light';
                } else {
                    this.theme = 'dark';
                }
                document.documentElement.setAttribute('data-theme', this.theme);
            },
            toggleTheme: function () {
                this.theme = this.theme === 'light' ? 'dark' : 'light';
                document.documentElement.setAttribute('data-theme', this.theme);
                localStorage.setItem('ll-download-theme', this.theme);
            },
            detectPlatform: function () {
                var ua = navigator.userAgent || '';
                if (/iPhone|iPad|iPod/i.test(ua)) {
                    this.detectedKey = 'ios';
                } else if (/Android/i.test(ua)) {
                    this.detectedKey = 'android';
                } else if (/Windows/i.test(ua)) {
                    this.detectedKey = 'windows-x64';
                } else {
                    this.detectedKey = 'macos-arm64';
                }
            },
            initRevealObserver: function () {
                this.$nextTick(function () {
                    var els = document.querySelectorAll('.reveal');
                    if (typeof IntersectionObserver === 'undefined') {
                        Array.prototype.forEach.call(els, function (el) {
                            el.classList.add('is-visible');
                        });
                        return;
                    }
                    var observer = new IntersectionObserver(
                        function (entries) {
                            entries.forEach(function (entry) {
                                if (entry.isIntersecting) {
                                    entry.target.classList.add('is-visible');
                                    observer.unobserve(entry.target);
                                }
                            });
                        },
                        { threshold: 0.12 }
                    );
                    Array.prototype.forEach.call(els, function (el) {
                        observer.observe(el);
                    });
                });
            },
            setActiveNav: function (id) {
                this.activeNav = id;
                this.navClickLockUntil = Date.now() + 700;
            },
            initNavScrollSpy: function () {
                var self = this;
                var ids = ['downloads', 'features', 'changelog'];
                var hash = (window.location.hash || '').replace(/^#/, '');
                if (ids.indexOf(hash) !== -1) {
                    self.activeNav = hash;
                }
                var onScroll = function () {
                    if (Date.now() < self.navClickLockUntil) {
                        return;
                    }
                    var doc = document.documentElement;
                    var anchorY = Math.min(Math.max(window.innerHeight * 0.35, 160), 320);
                    var current = ids[0];
                    for (var i = 0; i < ids.length; i++) {
                        var el = document.getElementById(ids[i]);
                        if (el && el.getBoundingClientRect().top <= anchorY) {
                            current = ids[i];
                        }
                    }
                    if (window.innerHeight + window.scrollY >= doc.scrollHeight - 8) {
                        current = ids[ids.length - 1];
                    }
                    self.activeNav = current;
                };
                self.navScrollHandler = onScroll;
                window.addEventListener('scroll', onScroll, { passive: true });
                self.$nextTick(onScroll);
            },
            setFilter: function (key) {
                this.activeFilter = key;
            },
            isMobilePlatform: function (key) {
                return key === 'ios' || key === 'android';
            },
            isApplePlatform: function (key) {
                return typeof key === 'string' && (key.indexOf('mac') === 0 || key === 'ios');
            },
            isWindowsPlatform: function (key) {
                return typeof key === 'string' && key.indexOf('win') === 0;
            },
            isAndroidPlatform: function (key) {
                return key === 'android';
            },
            getPlatformBadgeText: function (pkg) {
                if (pkg.badge === 'recommended') return '推荐下载';
                return this.isMobilePlatform(pkg.key) ? '移动端' : '桌面端';
            },
            onCardMouseMove: function (e) {
                var card = e.currentTarget;
                if (!card) return;
                var rect = card.getBoundingClientRect();
                card.style.setProperty('--mx', e.clientX - rect.left + 'px');
                card.style.setProperty('--my', e.clientY - rect.top + 'px');
            },
            onTiltMove: function (e) {
                var card = e.currentTarget;
                if (!card) return;
                var r = card.getBoundingClientRect();
                var x = (e.clientX - r.left) / r.width - 0.5;
                var y = (e.clientY - r.top) / r.height - 0.5;
                this.tiltTransform = 'rotateY(' + (x * 10).toFixed(2) + 'deg) rotateX(' + (-y * 10).toFixed(2) + 'deg)';
            },
            onTiltLeave: function () {
                this.tiltTransform = 'rotateY(0deg) rotateX(0deg)';
            },
            handleDownloadClick: function (name) {
                this.showToast('正在准备下载：' + (name || this.primaryDownloadLabel));
            },
            showToast: function (msg) {
                var self = this;
                self.toastMsg = msg;
                self.toastVisible = true;
                if (self.toastTimer) {
                    clearTimeout(self.toastTimer);
                }
                self.toastTimer = setTimeout(function () {
                    self.toastVisible = false;
                }, 2800);
            }
        }
    });
})();
