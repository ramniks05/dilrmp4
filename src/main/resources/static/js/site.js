/* DILRMP-MIS 4.0 public pages: main menu toggle, current-page highlight, accessibility opener. */
(function () {
    'use strict';

    function openUx4gAccessibility() {
        var panel = document.getElementById('uw-main');
        var trigger = document.getElementById('uw-widget-custom-trigger');
        if (panel) {
            panel.style.right = '0';
            var focusable = panel.querySelector('button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])');
            if (focusable) {
                focusable.focus();
            }
            return;
        }
        if (trigger) {
            trigger.click();
        }
    }

    function initAccessibilityButton() {
        document.querySelectorAll('[data-hp-a11y-open]').forEach(function (btn) {
            if (btn.getAttribute('data-hp-a11y-ready')) {
                return;
            }
            btn.setAttribute('data-hp-a11y-ready', '1');
            btn.addEventListener('click', function () {
                openUx4gAccessibility();
            });
        });
    }

    function announceShare(message) {
        var live = document.getElementById('hp-share-status');
        if (!live) {
            live = document.createElement('div');
            live.id = 'hp-share-status';
            live.className = 'hp-share-status';
            live.setAttribute('role', 'status');
            live.setAttribute('aria-live', 'polite');
            var actions = document.querySelector('.hp-details__actions');
            if (actions && actions.parentNode) {
                actions.parentNode.insertBefore(live, actions.nextSibling);
            } else {
                document.body.appendChild(live);
            }
        }
        live.textContent = message;
    }

    function initShareButtons() {
        document.querySelectorAll('[data-hp-share]').forEach(function (btn) {
            if (btn.getAttribute('data-hp-share-ready')) {
                return;
            }
            btn.setAttribute('data-hp-share-ready', '1');
            btn.addEventListener('click', function () {
                var url = window.location.href;
                var title = document.title || 'DILRMP-MIS 4.0';
                if (navigator.share) {
                    navigator.share({ title: title, url: url }).then(function () {
                        announceShare('Page shared.');
                    }).catch(function () {});
                    return;
                }
                if (navigator.clipboard && navigator.clipboard.writeText) {
                    navigator.clipboard.writeText(url).then(function () {
                        announceShare('Link copied to clipboard.');
                    }).catch(function () {
                        window.prompt('Copy this link', url);
                    });
                    return;
                }
                window.prompt('Copy this link', url);
            });
        });
    }

    function init() {
        initAccessibilityButton();
        initShareButtons();

        var nav = document.querySelector('.hp-nav');
        var toggle = document.querySelector('[data-hp-nav-toggle]');
        if (!nav) { return; }

        if (toggle) {
            toggle.addEventListener('click', function () {
                var open = nav.classList.toggle('is-open');
                toggle.setAttribute('aria-expanded', String(open));
            });
            document.addEventListener('keydown', function (event) {
                if (event.key === 'Escape' && nav.classList.contains('is-open')) {
                    nav.classList.remove('is-open');
                    toggle.setAttribute('aria-expanded', 'false');
                }
            });
        }

        var path = window.location.pathname.replace(/\/+$/, '') || '/';
        nav.querySelectorAll('.hp-nav__menu a[href]').forEach(function (link) {
            if (link.target === '_blank') { return; }
            var linkPath = new URL(link.href, window.location.href).pathname.replace(/\/+$/, '') || '/';
            var current = linkPath === path || (linkPath === '/' && path === '/site/home-preview');
            link.classList.toggle('is-active', current);
            if (current) { link.setAttribute('aria-current', 'page'); }
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
