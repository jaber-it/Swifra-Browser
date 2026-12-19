package com.swifra.browser.core.media.sniffer

/**
 * Dual-layer JavaScript payloads injected into WebView pages:
 * 1. VIDEO_SNIFFER_JS: Hooks <video>, <source>, MutationObserver, play events,
 *    window.fetch, and XMLHttpRequest to detect direct and streaming media URLs.
 * 2. READER_MODE_JS: Strips clutter and applies a clean, distraction-free AMOLED-friendly
 *    reading layout.
 */
object VideoSnifferScript {

    const val JS_BRIDGE_NAME = "SwifraBridge"

    val VIDEO_SNIFFER_JS: String = """
        (function() {
            if (window.__swifraSnifferInjected) return;
            window.__swifraSnifferInjected = true;

            var mediaPattern = /\.(mp4|m3u8|webm|mpd)(\?.*|#.*)?$/i;
            var seenUrls = new Set();

            function reportMedia(url, mime, poster, duration) {
                if (!url || typeof url !== 'string') return;
                if (url.startsWith('blob:') || url.startsWith('data:')) return;
                try {
                    var resolved = new URL(url, window.location.href).href;
                    if (seenUrls.has(resolved)) return;
                    seenUrls.add(resolved);
                    var resolvedPoster = '';
                    if (poster && typeof poster === 'string') {
                        try { resolvedPoster = new URL(poster, window.location.href).href; } catch (e) {}
                    }
                    var dur = (typeof duration === 'number' && isFinite(duration) && duration > 0) ? duration : -1;
                    var nameFromUrl = resolved.split('/').pop().split('?')[0].split('#')[0];
                    var title = document.title || nameFromUrl || 'Video';
                    if (window.$JS_BRIDGE_NAME && window.$JS_BRIDGE_NAME.onMediaDetected) {
                        window.$JS_BRIDGE_NAME.onMediaDetected(
                            resolved,
                            title,
                            mime || '',
                            window.location.href,
                            resolvedPoster,
                            dur
                        );
                    }
                } catch (e) {}
            }

            function scanElement(el) {
                if (!el) return;
                if (el.tagName === 'VIDEO') {
                    var poster = el.poster || '';
                    var dur = (typeof el.duration === 'number' && isFinite(el.duration)) ? el.duration : -1;
                    if (el.currentSrc) reportMedia(el.currentSrc, 'video/mp4', poster, dur);
                    if (el.src) reportMedia(el.src, 'video/mp4', poster, dur);
                    var sources = el.querySelectorAll('source');
                    for (var i = 0; i < sources.length; i++) {
                        if (sources[i].src) reportMedia(sources[i].src, sources[i].type || 'video/mp4', poster, dur);
                    }
                } else if (el.tagName === 'SOURCE' && el.src) {
                    var parentVid = el.closest ? el.closest('video') : el.parentElement;
                    var pPoster = (parentVid && parentVid.poster) ? parentVid.poster : '';
                    var pDur = (parentVid && typeof parentVid.duration === 'number' && isFinite(parentVid.duration)) ? parentVid.duration : -1;
                    reportMedia(el.src, el.type || 'video/mp4', pPoster, pDur);
                }
            }

            function scanDocument() {
                var videos = document.querySelectorAll('video, source');
                for (var i = 0; i < videos.length; i++) {
                    scanElement(videos[i]);
                }
            }

            // 1. Initial DOM scan
            scanDocument();

            // 2. Capture play events on dynamically created videos
            document.addEventListener('play', function(e) {
                scanElement(e.target);
            }, true);

            // 3. Observe DOM mutations for late-injected video elements
            try {
                var observer = new MutationObserver(function(mutations) {
                    for (var i = 0; i < mutations.length; i++) {
                        var added = mutations[i].addedNodes;
                        for (var j = 0; j < added.length; j++) {
                            var node = added[j];
                            if (node.nodeType === 1) {
                                scanElement(node);
                                if (node.querySelectorAll) {
                                    var nested = node.querySelectorAll('video, source');
                                    for (var k = 0; k < nested.length; k++) scanElement(nested[k]);
                                }
                            }
                        }
                    }
                });
                if (document.documentElement) {
                    observer.observe(document.documentElement, { childList: true, subtree: true });
                }
            } catch (e) {}

            // 4. Hook window.fetch for manifest/media requests
            if (window.fetch) {
                var origFetch = window.fetch;
                window.fetch = function(input, init) {
                    try {
                        var reqUrl = (typeof input === 'string') ? input : (input && input.url);
                        if (reqUrl && mediaPattern.test(reqUrl)) {
                            reportMedia(reqUrl, '');
                        }
                    } catch (e) {}
                    return origFetch.apply(this, arguments);
                };
            }

            // 5. Hook XMLHttpRequest.prototype.open
            if (window.XMLHttpRequest) {
                var origOpen = XMLHttpRequest.prototype.open;
                XMLHttpRequest.prototype.open = function(method, url) {
                    try {
                        if (typeof url === 'string' && mediaPattern.test(url)) {
                            reportMedia(url, '');
                        }
                    } catch (e) {}
                    return origOpen.apply(this, arguments);
                };
            }
        })();
    """.trimIndent()

    val READER_MODE_JS: String = """
        (function() {
            if (window.__swifraReaderActive) {
                window.location.reload();
                return;
            }
            window.__swifraReaderActive = true;
            var article = document.querySelector('article') || document.querySelector('main') || document.body;
            var title = document.title || '';
            var contentHtml = article ? article.innerHTML : document.body.innerHTML;
            document.head.innerHTML = '<meta name="viewport" content="width=device-width, initial-scale=1.0">' +
                '<style>' +
                'body { background: #090D16; color: #E2E8F0; font-family: -apple-system, Roboto, sans-serif; ' +
                'line-height: 1.75; font-size: 18px; max-width: 680px; margin: 0 auto; padding: 24px 20px 80px; }' +
                'h1, h2, h3 { color: #F8FAFC; line-height: 1.3; }' +
                'a { color: #22D3EE; text-decoration: none; }' +
                'img { max-width: 100%; height: auto; border-radius: 12px; margin: 16px 0; }' +
                'nav, footer, aside, iframe, script, style, .ad, [class*="ads"] { display: none !important; }' +
                '</style>';
            document.body.innerHTML = '<h1>' + title.replace(/</g, '&lt;') + '</h1>' + contentHtml;
        })();
    """.trimIndent()
}
