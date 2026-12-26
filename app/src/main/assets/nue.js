// 나무위키의 클래스 이름은 난독화되어 수시로 바뀌므로 쓰지 않는다.
window.__nue = window.__nue || (function () {
    var HEADINGS = '[id^="s-"]';

    function locate() {
        var header = document.querySelector('h1');
        while (header && header.parentElement && !header.parentElement.querySelector('a[href*="creativecommons.org"]')) {
            header = header.parentElement;
        }
        if (!header || !header.parentElement) return null;
        var article = header.parentElement;
        var body = largest([].filter.call(article.children, function (e) { return e !== header; }));
        if (!body) return null;
        var marks = body.querySelectorAll(HEADINGS), root;
        if (marks.length > 1) {
            root = marks[0];
            while (!root.contains(marks[marks.length - 1])) root = root.parentElement;
        } else {
            root = largest(body.children) || body;
        }
        return { article: article, header: header, body: body, root: root };
    }

    function largest(elements) {
        return [].reduce.call(elements, function (a, b) {
            return !a || b.textContent.length > a.textContent.length ? b : a;
        }, null);
    }

    function headingText(mark) {
        var h = mark.closest('h1,h2,h3,h4,h5,h6') || mark.parentElement;
        return h.textContent.replace('[편집]', '').replace(/\s+/g, ' ').trim();
    }

    var SKIP = /^(STYLE|SCRIPT|NOSCRIPT|IFRAME|IMG|SVG|BUTTON|ANNOTATION)$/i;
    var BLOCK = /^(DIV|P|LI|UL|OL|TR|TABLE|BLOCKQUOTE|DL|DT|DD|DETAILS|PRE|HR)$/;

    function isNavigation(el) {
        var total = el.textContent.replace(/\s+/g, '').length, linked = 0;
        el.querySelectorAll('a').forEach(function (a) { linked += a.textContent.replace(/\s+/g, '').length; });
        return total > 0 && linked / total > 0.6;
    }

    var ended;
    var links;
    var noted;

    function note(href) {
        var id = href.slice(1), mark = document.getElementById(id);
        if (!mark) try { mark = document.getElementById(decodeURIComponent(id)); } catch (e) { return ''; }
        if (!mark || noted[mark.id]) return '';
        noted[mark.id] = true;
        var inner = [];
        mark.parentElement.childNodes.forEach(function (c) { write(c, inner); });
        inner = inner.join('').replace(/\s+/g, ' ').trim();
        return inner && ' (각주: ' + inner + ')';
    }

    function isStruck(el) {
        return /^(DEL|S|STRIKE)$/.test(el.tagName) || /line-through/.test(el.getAttribute('style') || '');
    }

    function isNotice(line) {
        line = line.trim();
        if (/^편집 보호된 문서입니다\.( 문서의 ACL 탭을 확인하세요\.)?$/.test(line)) return true;
        var rest = line.replace(/^.{1,80}?(은|는|\(는\)|\(은\)) 여기로 연결됩니다\.\s*/, '');
        if (!rest) return true;
        return /내용은 .*(문서|문단|부분|항목).*참고하십시오\.$/.test(rest) && !/[다요]\.\s/.test(rest);
    }

    function hasNotes(el) {
        return [].some.call(el.querySelectorAll('a[href^="#fn-"]'), function (a) { return !a.closest('details'); });
    }

    function write(node, out) {
        if (ended) return;
        if (node.nodeType === 3) { out.push(node.data.replace(/\s+/g, ' ')); return; }
        if (node.nodeType !== 1 || SKIP.test(node.tagName)) return;
        var tag = node.tagName, href = tag === 'A' ? node.getAttribute('href') || '' : '';
        if (href.indexOf('/edit/') === 0 || href.indexOf('#rfn-') === 0) return;
        if (href.indexOf('/w/') === 0) try { links[decodeURIComponent(href.slice(3).split(/[?#]/)[0])] = true; } catch (e) { }
        if (href.indexOf('#fn-') === 0) { out.push(note(href)); return; }
        if (node.firstElementChild && node.firstElementChild.id.indexOf('fn-') === 0) { ended = true; return; }
        if (tag === 'SUMMARY' && /펼치기|접기/.test(node.textContent)) return;
        if (tag === 'DETAILS' && isNavigation(node)) return;
        if (tag === 'BR') { out.push('\n'); return; }
        if ((tag === 'TD' || tag === 'TH') && !node.querySelector('table')) {
            var cell = [];
            node.childNodes.forEach(function (c) { write(c, cell); });
            out.push(cell.join('').trim().replace(/\s*\n\s*/g, ' / ') + ' | ');
            return;
        }
        if (isStruck(node)) {
            var struck = [];
            node.childNodes.forEach(function (c) { write(c, struck); });
            struck = struck.join('');
            out.push(struck.trim() ? '~~' + struck.trim() + '~~' : struck);
            return;
        }
        var heading = /^H([1-6])$/.exec(tag);
        if (heading) out.push('\n\n' + '######'.slice(0, +heading[1]) + ' ');
        else if (BLOCK.test(tag)) out.push('\n');
        node.childNodes.forEach(function (c) { write(c, out); });
        if (heading || BLOCK.test(tag)) out.push('\n');
    }

    function text(root) {
        noted = {};
        links = Object.create(null);
        var browse = 0;
        var out = [], started = !root.querySelector(HEADINGS);
        [].forEach.call(root.children, function (block) {
            var marks = block.querySelectorAll(HEADINGS);
            if (marks.length) {
                var level = marks[0].id.split('.').length;
                if (!browse || level <= browse) {
                    browse = marks.length === 1 && /^[\d.]*\s*(관련 )?둘러보기( 틀)?$/.test(headingText(marks[0])) ? level : 0;
                }
            }
            if (browse) return;
            if (marks.length) started = true;
            else if (!started && block.querySelector('table') && !hasNotes(block) && isNavigation(block)) return;
            if (!block.querySelector(HEADINGS) && block.querySelectorAll('a[href^="#s-"]').length > 2) return;
            ended = false;
            write(block, out);
        });
        return out.join('').replace(/\[편집\]/g, '').replace(/[ \u00a0]*\n[ \u00a0]*/g, '\n')
            .replace(/([ \u00a0]*\|[ \u00a0]*)+(\n|$)/g, '\n')
            .split('\n').filter(function (l) { return !isNotice(l); }).join('\n').replace(/\n{3,}/g, '\n\n').trim();
    }

    function clean(el) {
        el.querySelectorAll('iframe').forEach(function (f) {
            var m = /^https:\/\/(www\.youtube(-nocookie)?\.com|tv\.kakao\.com|embed\.nicovideo\.jp|player\.vimeo\.com)\//.exec(f.src);
            if (!m) { f.remove(); return; }
            var a = document.createElement('a');
            a.href = f.src;
            a.textContent = '▶ 동영상 (온라인): ' + f.src;
            f.replaceWith(a);
        });
        el.querySelectorAll('script,noscript,ins,button,input,form,object,embed,link,meta,base').forEach(function (e) { e.remove(); });
        el.querySelectorAll('a[href^="/edit/"]').forEach(function (a) { a.remove(); });
        [el].concat([].slice.call(el.querySelectorAll('*'))).forEach(function (e) {
            [].slice.call(e.attributes).forEach(function (a) {
                if (/^on/i.test(a.name) || /^\s*javascript:/i.test(a.value)) e.removeAttribute(a.name);
            });
            if (e.tagName === 'IMG') {
                var src = e.getAttribute('data-src') || e.getAttribute('src');
                if (src) e.setAttribute('src', new URL(src, location.href).href);
                ['srcset', 'data-src', 'loading'].forEach(function (n) { e.removeAttribute(n); });
            } else if (e.tagName === 'A' && e.hasAttribute('href') && e.getAttribute('href')[0] !== '#') {
                e.setAttribute('href', new URL(e.getAttribute('href'), location.href).href);
            }
            if (e.style && /url\(/.test(e.getAttribute('style') || '')) {
                e.setAttribute('style', absoluteUrls(e.getAttribute('style'), location.href));
            }
        });
        return el;
    }

    function dropEmpty(parent) {
        [].slice.call(parent.children).forEach(function (e) {
            if (!e.textContent.trim() && !e.matches('hr,img,style') && !e.querySelector('img,hr,video,audio,svg,style')) e.remove();
        });
    }

    function absoluteUrls(css, base) {
        return css.replace(/url\(\s*(["']?)([^"')]+)\1\s*\)/g, function (all, q, u) {
            if (/^(data:|#)/.test(u)) return all;
            try { return 'url(' + q + new URL(u, base).href + q + ')'; } catch (e) { return all; }
        });
    }

    function styles() {
        return [].map.call(document.styleSheets, function (s) {
            try {
                // 나무위키는 원본 CSS의 light-dark()를 현재 테마 색으로 굳힌 사본을 덧붙인다.
                // 원본만 남겨야 저장본에서도 야간 모드를 켜고 끌 수 있다.
                if (s.ownerNode && s.ownerNode.hasAttribute('data-href')) return '';
                return absoluteUrls([].map.call(s.cssRules, function (r) { return r.cssText; }).join('\n'), s.href || location.href);
            } catch (e) { return ''; }
        }).join('\n');
    }

    function extract(withHtml) {
        var at = locate();
        if (!at) return null;
        var time = at.header.querySelector('time');
        var old = /이전 버전\((\d{4}-\d\d-\d\d \d\d:\d\d:\d\d)/.exec(at.body.textContent);
        var rev = /\(r(\d+) 판\)/.exec(at.header.textContent);
        var result = {
            modified: time ? time.textContent.trim() : old ? old[1] : '',
            revision: rev ? 'r' + rev[1] : '',
            text: text(at.root)
        };
        result.links = Object.keys(links);
        if (withHtml) {
            var body = at.body.cloneNode(true), path = [], e = at.root;
            for (; e !== at.body; e = e.parentElement) path.unshift([].indexOf.call(e.parentElement.children, e));
            var root = path.reduce(function (p, i) { return p.children[i]; }, body);
            clean(body);
            dropEmpty(root);
            dropEmpty(body);
            var article = at.article.cloneNode(false);
            article.appendChild(document.createElement('nue-header'));
            article.appendChild(body);
            var footer = at.article.lastElementChild;
            if (footer !== at.body && footer !== at.header) article.appendChild(clean(footer.cloneNode(true)));
            var node = article;
            for (e = at.article.parentElement; e && e !== document.body; e = e.parentElement) {
                var shell = e.cloneNode(false);
                shell.style.paddingTop = '0';
                shell.appendChild(node);
                node = shell;
            }
            result.html = node.outerHTML;
            result.css = styles();
        }
        return JSON.stringify(result);
    }

    function source() {
        var best = '';
        document.querySelectorAll('textarea,pre').forEach(function (e) {
            if (/captcha/i.test(e.name + e.id)) return;
            var s = e.tagName === 'TEXTAREA' ? e.value : e.textContent;
            if (s.length > best.length) best = s;
        });
        var h1 = document.querySelector('h1'), rev = /\br(\d+)\b/.exec(h1 ? h1.textContent : '');
        return best.trim() ? JSON.stringify({ text: best, revision: rev ? 'r' + rev[1] : '' }) : null;
    }

    function toc() {
        return JSON.stringify([].map.call(document.querySelectorAll(HEADINGS), function (a) {
            return { id: a.id, level: a.id.split('.').length - 1, text: headingText(a) };
        }));
    }

    function go(id) {
        var el = document.getElementById(id);
        if (!el) return;
        for (var d = el.closest('details'); d; d = d.parentElement.closest('details')) d.open = true;
        el.scrollIntoView();
    }

    var night = null;
    function applyNight() {
        if (night === null || !document.body) return;
        var on = night ? 'theseed-dark-mode' : 'theseed-light-mode', off = night ? 'theseed-light-mode' : 'theseed-dark-mode';
        if (document.body.classList.contains(off) || !document.body.classList.contains(on)) {
            document.body.classList.remove(off);
            document.body.classList.add(on);
        }
    }
    function setNight(value) { night = value; applyNight(); }
    if (document.body) new MutationObserver(applyNight).observe(document.body, { attributes: true, attributeFilter: ['class'] });

    var showHeader = true;
    function searchInput() { return document.querySelector('input[type="search"]'); }

    function applyHeader() {
        var bar = searchInput(), h1 = document.querySelector('h1');
        if (!bar || !h1) return;
        while (bar.parentElement && !bar.parentElement.contains(h1)) bar = bar.parentElement;
        if (!bar.parentElement) return;
        var display = showHeader ? '' : 'none', padding = showHeader ? '' : '0';
        if (bar.style.display !== display) bar.style.display = display;
        for (var e = h1; e && !e.contains(bar); e = e.parentElement) {
            if (showHeader ? e.style.paddingTop === '0px' : parseFloat(getComputedStyle(e).paddingTop) >= 32) e.style.paddingTop = padding;
        }
    }
    function setHeader(value) { showHeader = value; applyHeader(); }

    var hideAds = false, observing = false, adTimer = 0;

    function plain(e) { return e.textContent.replace(/\s+/g, ''); }

    // 파워링크 광고는 본문 표처럼 그려지지만, 표 전체를 문단 링크(#s-…)로 감싼다. 문서 문법으로는 만들 수 없는 모양이다.
    function removeAds() {
        var at = hideAds && !document.querySelector('nue-header') && locate();
        if (!at) return;
        document.querySelectorAll('a[href^="#"] > table').forEach(function (t) {
            var e = t.parentElement.closest('table') || t.parentElement;
            if (e.closest('[data-nue-ad]')) return;
            while (e.parentElement && !e.parentElement.querySelector('h1,' + HEADINGS) && plain(e.parentElement) === plain(e)) e = e.parentElement;
            hide(e);
        });
        at.article.querySelectorAll('div').forEach(function (e) {
            if (e.offsetHeight < 50 || e.contains(at.root) || e.closest('[data-nue-ad]')) return;
            if (plain(e) || e.querySelector('img,svg,video,audio,canvas,input,textarea,hr,table,iframe[src*="//"]')) return;
            if ([e].concat([].slice.call(e.querySelectorAll('*'))).some(isPainted)) return;
            hide(e);
        });
    }

    function isPainted(e) {
        var c = getComputedStyle(e);
        return c.backgroundImage !== 'none' || !/^(transparent|rgba\(.*, 0\))$/.test(c.backgroundColor) || parseFloat(c.borderTopWidth) > 0;
    }

    function hide(e) {
        e.setAttribute('data-nue-ad', '');
        e.style.setProperty('display', 'none', 'important');
    }

    function setAdBlock(value) {
        hideAds = value;
        removeAds();
        if (!value || observing || !document.body) return;
        observing = true;
        new MutationObserver(function () {
            if (!adTimer) adTimer = setTimeout(function () { adTimer = 0; removeAds(); }, 200);
        }).observe(document.body, { childList: true, subtree: true });
    }

    var pending = 0;
    if (document.head) new MutationObserver(function () {
        clearTimeout(pending);
        pending = setTimeout(applyHeader, 100);
    }).observe(document.head, { childList: true, subtree: true, characterData: true });

    function suggestions() {
        for (var e = searchInput(); e && !e.querySelector('a[href="/RecentChanges"]'); e = e.parentElement) {
            var names = [].map.call(e.querySelectorAll('a[href="#"]'), function (a) { return a.textContent.trim(); })
                .filter(function (t) { return t; });
            if (names.length) return JSON.stringify(names);
        }
        return '[]';
    }

    function suggest(query) {
        var input = searchInput();
        if (!input) return null;
        var before = suggestions();
        Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(input, query);
        input.dispatchEvent(new Event('input', { bubbles: true }));
        input.dispatchEvent(new FocusEvent('focus'));
        return before;
    }

    function closeSuggestions() {
        if (suggest('') === null) return;
        searchInput().focus();
        searchInput().blur();
    }

    var popup = null;
    function closePopup() { if (popup) { popup.remove(); popup = null; } }
    window.addEventListener('click', function (ev) {
        var a = ev.target.closest && ev.target.closest('a[href^="#fn-"]');
        if (!a) {
            if (popup && !popup.contains(ev.target)) closePopup();
            return;
        }
        var id = a.getAttribute('href').slice(1);
        var mark = document.getElementById(id) || document.getElementById(decodeURIComponent(id));
        if (!mark) return;
        ev.preventDefault();
        ev.stopImmediatePropagation();
        closePopup();
        var note = mark.parentElement.cloneNode(true);
        note.querySelectorAll('[id]').forEach(function (e) { e.removeAttribute('id'); });
        popup = document.createElement('div');
        var dark = document.body.classList.contains('theseed-dark-mode');
        popup.style.cssText = 'position:fixed;left:0;right:0;bottom:0;z-index:2147483647;max-height:45vh;overflow:auto;' +
            'box-sizing:border-box;padding:18px 20px 24px;font-size:15px;line-height:1.6;border-radius:16px 16px 0 0;' +
            'box-shadow:0 -4px 24px rgba(0,0,0,.35);' + (dark ? 'background:#2d2f34;color:#e0e0e0' : 'background:#fff;color:#212529');
        popup.appendChild(note);
        document.body.appendChild(popup);
    }, true);

    return { extract: extract, source: source, toc: toc, go: go, setNight: setNight, setHeader: setHeader, setAdBlock: setAdBlock,
        suggest: suggest, suggestions: suggestions, closeSuggestions: closeSuggestions };
})();
