/* DoLR presentation map: States/UTs coloured by user-defined groups, drawn as SVG from the
   BharatMaps State boundary layer so the download is a clean, full-resolution image. */
(function () {
    "use strict";

    var root = document.getElementById("dpmRoot");
    if (!root) { return; }

    var STATE_LAYER_URL = "https://mapservice.gov.in/gismapservice/rest/services/BharatMapService/Admin_Boundary_Village/MapServer/0";
    var SERVICE_TOKEN = "RC8vcGojsNt3GLCKzRWLKMVSh4e-HQVPx3QaXecXrUwIFIB37XRG_aJwIsX6bMd7";
    var STORE_KEY = "dilrmp.dolrProgressMap.v2";
    var OLD_STORE_KEY = "dilrmp.dolrProgressMap.v1";
    var PALETTE = ["#059212", "#FFDB00", "#FF9A00", "#FF0000", "#1d4ed8", "#7c3aed", "#0891b2", "#db2777", "#65a30d", "#78350f"];
    /* Older or short State/UT names (letters only, lower case) to State LGD code. */
    var NAME_ALIASES = {
        orissa: "21", pondicherry: "34", uttaranchal: "5", jk: "1", jandk: "1",
        an: "35", andn: "35", anislands: "35", nct: "7", newdelhi: "7",
        dnh: "38", dnhdd: "38", dnhanddd: "38", dadraandnagarhavelianddamananddiu: "38", damananddiu: "38", dadraandnagarhaveli: "38",
        telengana: "36", chattisgarh: "22", chhatisgarh: "22", tamilnadu: "33"
    };
    var FONT = "'Segoe UI', 'Noto Sans', Arial, sans-serif";

    var states = [];          // [{ lgd, name, rings, labelPoint, labelSize }]
    var stateBounds = null;   // Web Mercator extent of all States/UTs
    var config = loadConfig();
    var activeGroup = 0;
    var currentSvg = "";
    var lastSize = null;      // pixel size of currentSvg after trimming
    var refreshTimer = null;

    function $(id) { return document.getElementById(id); }

    function defaultConfig() {
        return {
            title: "DILRMP Progress: State/UT-wise",
            subtitle: "",
            legendTitle: "Progress",
            note: "Source: DILRMP MIS, Department of Land Resources, Government of India",
            size: "1920x1080",
            legendPos: "bay",
            labels: "none",
            showCounts: true,
            trim: true,
            background: "#ffffff",
            others: { label: "Not applicable / No data", color: "#e5e7eb", show: true },
            groups: [
                { label: "Above 90%", color: "#059212", codes: "" },
                { label: "65% - 90%", color: "#FFDB00", codes: "" },
                { label: "30% - 65%", color: "#FF9A00", codes: "" },
                { label: "Below 30%", color: "#FF0000", codes: "" }
            ]
        };
    }

    function loadConfig() {
        try {
            var saved = JSON.parse(localStorage.getItem(STORE_KEY) || "null");
            if (!saved) {
                // Settings saved before the Tamil Nadu–Andaman legend position existed.
                saved = JSON.parse(localStorage.getItem(OLD_STORE_KEY) || "null");
                if (saved && saved.legendPos === "inside") { saved.legendPos = "bay"; }
            }
            if (saved && Array.isArray(saved.groups)) { return normaliseConfig(saved); }
        } catch (e) { /* fall back to defaults */ }
        return defaultConfig();
    }

    function normaliseConfig(c) {
        var d = defaultConfig();
        var out = {};
        Object.keys(d).forEach(function (k) { out[k] = c[k] !== undefined ? c[k] : d[k]; });
        out.others = Object.assign({}, d.others, c.others || {});
        out.groups = (c.groups || []).map(function (g, i) {
            return {
                label: String(g.label || ""),
                color: /^#[0-9a-f]{6}$/i.test(g.color) ? g.color : PALETTE[i % PALETTE.length],
                codes: Array.isArray(g.codes) ? g.codes.join(", ") : String(g.codes || "")
            };
        });
        return out;
    }

    function saveConfig() {
        try { localStorage.setItem(STORE_KEY, JSON.stringify(config)); } catch (e) { /* storage full or blocked */ }
    }

    function showMessage(type, text) {
        var box = $("dpmMessage");
        box.className = "small mb-2 text-" + type;
        box.textContent = text || "";
    }

    function esc(s) {
        return String(s).replace(/[&<>"']/g, function (c) {
            return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c];
        });
    }

    function displayName(s) {
        s = String(s || "").trim();
        if (s !== s.toUpperCase()) { return s; }
        return s.toLowerCase().replace(/\b([a-z])/g, function (m) { return m.toUpperCase(); })
            .replace(/\b(And|Of|The)\b/g, function (m) { return m.toLowerCase(); });
    }

    function normName(s) { return String(s || "").toLowerCase().replace(/&/g, "and").replace(/[^a-z]/g, ""); }

    /* ---------- Settings form ---------- */

    function fillForm() {
        $("dpmTitle").value = config.title;
        $("dpmSubtitle").value = config.subtitle;
        $("dpmLegendTitle").value = config.legendTitle;
        $("dpmNote").value = config.note;
        $("dpmSize").value = config.size;
        $("dpmLegendPos").value = config.legendPos;
        $("dpmLabels").checked = config.labels === "names";
        $("dpmShowCounts").checked = !!config.showCounts;
        $("dpmTrim").checked = !!config.trim;
        $("dpmBackground").value = config.background;
        $("dpmOthersLabel").value = config.others.label;
        $("dpmOthersColor").value = config.others.color;
        $("dpmOthersShow").checked = !!config.others.show;
        renderGroupRows();
    }

    function readForm() {
        config.title = $("dpmTitle").value;
        config.subtitle = $("dpmSubtitle").value;
        config.legendTitle = $("dpmLegendTitle").value;
        config.note = $("dpmNote").value;
        config.size = $("dpmSize").value;
        config.legendPos = $("dpmLegendPos").value;
        config.labels = $("dpmLabels").checked ? "names" : "none";
        config.showCounts = $("dpmShowCounts").checked;
        config.trim = $("dpmTrim").checked;
        config.background = $("dpmBackground").value;
        config.others.label = $("dpmOthersLabel").value;
        config.others.color = $("dpmOthersColor").value;
        config.others.show = $("dpmOthersShow").checked;
    }

    function renderGroupRows() {
        var holder = $("dpmGroups");
        holder.innerHTML = "";
        if (activeGroup >= config.groups.length) { activeGroup = Math.max(0, config.groups.length - 1); }
        config.groups.forEach(function (g, i) {
            var row = document.createElement("div");
            row.className = "dpm-group card card-body p-2 mb-2" + (i === activeGroup ? " is-active" : "");
            row.style.borderLeftColor = g.color;
            row.innerHTML =
                '<div class="form-row align-items-center">' +
                '<div class="col-auto"><input type="color" class="form-control form-control-sm dpm-g-color" title="Group colour"></div>' +
                '<div class="col"><input type="text" class="form-control form-control-sm dpm-g-label" maxlength="60" placeholder="Legend label, e.g. Above 90%" aria-label="Legend label"></div>' +
                '<div class="col-auto"><span class="badge badge-light border dpm-g-count">0</span></div>' +
                '<div class="col-auto btn-group btn-group-sm">' +
                '<button type="button" class="btn btn-outline-secondary dpm-g-up" title="Move up" aria-label="Move group up">&uarr;</button>' +
                '<button type="button" class="btn btn-outline-danger dpm-g-remove" title="Remove group" aria-label="Remove group">&times;</button>' +
                '</div></div>' +
                '<textarea class="form-control form-control-sm mt-2 dpm-g-codes" rows="2" aria-label="State LGD codes or names" ' +
                'placeholder="State/UT names or LGD codes, one per line or separated by commas, e.g. Maharashtra, Kerala, 33"></textarea>';
            var color = row.querySelector(".dpm-g-color");
            var label = row.querySelector(".dpm-g-label");
            var codes = row.querySelector(".dpm-g-codes");
            color.value = g.color;
            label.value = g.label;
            codes.value = g.codes;

            function activate() {
                activeGroup = i;
                Array.prototype.forEach.call(holder.children, function (el, j) { el.classList.toggle("is-active", j === i); });
            }
            row.addEventListener("focusin", activate);
            row.addEventListener("click", activate);
            color.addEventListener("input", function () { g.color = color.value; row.style.borderLeftColor = g.color; scheduleRefresh(); });
            label.addEventListener("input", function () { g.label = label.value; scheduleRefresh(); });
            codes.addEventListener("input", function () { g.codes = codes.value; scheduleRefresh(); });
            row.querySelector(".dpm-g-remove").addEventListener("click", function (e) {
                e.stopPropagation();
                if (g.codes.trim() && !confirm("Remove group \"" + (g.label || "untitled") + "\"?")) { return; }
                config.groups.splice(i, 1);
                renderGroupRows();
                scheduleRefresh();
            });
            row.querySelector(".dpm-g-up").addEventListener("click", function (e) {
                e.stopPropagation();
                if (i === 0) { return; }
                config.groups.splice(i - 1, 0, config.groups.splice(i, 1)[0]);
                activeGroup = i - 1;
                renderGroupRows();
                scheduleRefresh();
            });
            holder.appendChild(row);
        });
    }

    /* ---------- Resolving groups to States/UTs ---------- */

    function findState(token) {
        if (/^\d+$/.test(token)) {
            var code = String(Number(token));
            return states.filter(function (s) { return s.lgd === code; })[0] || null;
        }
        var n = normName(token);
        if (!n) { return null; }
        if (NAME_ALIASES[n]) { return findState(NAME_ALIASES[n]); }
        var exact = states.filter(function (s) { return normName(s.name) === n; });
        if (exact.length === 1) { return exact[0]; }
        var partial = states.filter(function (s) { return normName(s.name).indexOf(n) >= 0; });
        if (partial.length === 1) { return partial[0]; }
        // Longer official names, e.g. "Andaman and Nicobar Islands" or "NCT of Delhi".
        var longer = states.filter(function (s) { return n.indexOf(normName(s.name)) >= 0; });
        return longer.length === 1 ? longer[0] : null;
    }

    function splitTokens(text) {
        return String(text || "").split(/[,;\n\t]+/).map(function (t) { return t.trim(); }).filter(Boolean);
    }

    function resolveGroups() {
        var assign = {};
        var counts = config.groups.map(function () { return 0; });
        var unknown = [];
        var dupes = [];
        config.groups.forEach(function (g, gi) {
            splitTokens(g.codes).forEach(function (tok) {
                var s = findState(tok);
                if (!s) { unknown.push(tok); return; }
                if (assign[s.lgd] !== undefined) {
                    if (assign[s.lgd] !== gi) { dupes.push(s.name + " (" + (config.groups[assign[s.lgd]].label || "group " + (assign[s.lgd] + 1)) + ")"); }
                    return;
                }
                assign[s.lgd] = gi;
                counts[gi]++;
            });
        });
        return { assign: assign, counts: counts, unknown: unknown, dupes: dupes };
    }

    function showWarnings(res) {
        var parts = [];
        if (res.unknown.length) {
            parts.push("Not recognised: " + res.unknown.map(esc).join(", ") + ".");
        }
        if (res.dupes.length) {
            parts.push("Listed in more than one group (the first group is used): " + res.dupes.map(esc).join(", ") + ".");
        }
        $("dpmWarnings").innerHTML = parts.join("<br>");
    }

    function renderStateRows(res) {
        var filter = normName($("dpmStateFilter").value);
        var digits = ($("dpmStateFilter").value || "").replace(/\D/g, "");
        var body = $("dpmStateRows");
        body.innerHTML = "";
        states.forEach(function (s) {
            if (filter && normName(s.name).indexOf(filter) < 0 && !(digits && s.lgd.indexOf(digits) === 0)) { return; }
            var gi = res.assign[s.lgd];
            var g = gi !== undefined ? config.groups[gi] : null;
            var tr = document.createElement("tr");
            tr.title = "Add to the highlighted group";
            var tdCode = document.createElement("td");
            tdCode.textContent = s.lgd;
            var tdName = document.createElement("td");
            tdName.textContent = s.name;
            var tdGroup = document.createElement("td");
            var dot = document.createElement("span");
            dot.className = "dpm-dot";
            dot.style.background = g ? g.color : config.others.color;
            tdGroup.appendChild(dot);
            tdGroup.appendChild(document.createTextNode(g ? (g.label || "Group " + (gi + 1)) : "—"));
            tr.appendChild(tdCode);
            tr.appendChild(tdName);
            tr.appendChild(tdGroup);
            tr.addEventListener("click", function () { addStateToActiveGroup(s); });
            body.appendChild(tr);
        });
        if (!body.children.length) {
            body.innerHTML = '<tr><td colspan="3" class="text-muted text-center">No match</td></tr>';
        }
    }

    function addStateToActiveGroup(s) {
        if (!config.groups.length) {
            config.groups.push({ label: "Group 1", color: PALETTE[0], codes: "" });
            activeGroup = 0;
        }
        // Take the State/UT out of any other group first, so a click moves it.
        config.groups.forEach(function (g, gi) {
            var kept = splitTokens(g.codes).filter(function (tok) {
                var hit = findState(tok);
                return !(hit && hit.lgd === s.lgd && gi !== activeGroup);
            });
            g.codes = kept.join(", ");
        });
        var target = config.groups[activeGroup];
        var already = splitTokens(target.codes).some(function (tok) { var h = findState(tok); return h && h.lgd === s.lgd; });
        if (!already) { target.codes = splitTokens(target.codes).concat([s.lgd]).join(", "); }
        renderGroupRows();
        scheduleRefresh();
    }

    /* ---------- Bulk paste ---------- */

    function applyBulk() {
        var lines = $("dpmBulk").value.split(/\r?\n/).map(function (l) { return l.trim(); }).filter(Boolean);
        if (!lines.length) { showMessage("muted", "Nothing to apply."); return; }
        if ($("dpmBulkReplace").checked) { config.groups.forEach(function (g) { g.codes = ""; }); }
        var skipped = 0;
        lines.forEach(function (line) {
            // Excel copies use tabs; only fall back to commas when there is no tab, since some names contain commas.
            var cols = (line.indexOf("\t") >= 0 ? line.split("\t") : line.split(/[,;]/)).map(function (c) { return c.trim(); });
            if (cols.length < 2 || !cols[0] || !cols[1]) { skipped++; return; }
            var s = findState(cols[0]);
            if (!s) { skipped++; return; }
            var label = cols.slice(1).join(", ").trim();
            var g = config.groups.filter(function (x) { return x.label.trim().toLowerCase() === label.toLowerCase(); })[0];
            if (!g) {
                g = { label: label, color: PALETTE[config.groups.length % PALETTE.length], codes: "" };
                config.groups.push(g);
            }
            g.codes = splitTokens(g.codes).concat([s.lgd]).join(", ");
        });
        renderGroupRows();
        scheduleRefresh();
        showMessage(skipped ? "warning" : "success", "Applied " + (lines.length - skipped) + " line(s)"
            + (skipped ? "; skipped " + skipped + " line(s) with an unknown State/UT or missing group." : "."));
    }

    /* ---------- SVG map ---------- */

    function sizeOf() {
        var p = String(config.size).split("x");
        var w = Number(p[0]) || 1920, h = Number(p[1]) || 1080;
        return { w: w, h: h };
    }

    function fitFont(text, maxFs, maxWidth) {
        var len = Math.max(1, String(text).length);
        return Math.max(10, Math.min(maxFs, maxWidth / (len * 0.56)));
    }

    function backgroundColor() {
        return /^#[0-9a-f]{6}$/i.test(config.background) ? config.background : "#ffffff";
    }

    function isDark(hex) {
        var n = parseInt(hex.slice(1), 16);
        var r = (n >> 16) & 255, g = (n >> 8) & 255, b = n & 255;
        return (0.299 * r + 0.587 * g + 0.114 * b) < 140;
    }

    /* True when any State/UT boundary point, drawn at this scale and offset, falls inside rect. */
    function mapHitsRect(rect, scale, ox, oy) {
        for (var i = 0; i < states.length; i++) {
            var rings = states[i].rings;
            for (var r = 0; r < rings.length; r++) {
                var ring = rings[r];
                for (var p = 0; p < ring.length; p++) {
                    var x = ox + (ring[p][0] - stateBounds.xmin) * scale;
                    var y = oy + (stateBounds.ymax - ring[p][1]) * scale;
                    if (x >= rect.x1 && x <= rect.x2 && y >= rect.y1 && y <= rect.y2) { return true; }
                }
            }
        }
        return false;
    }

    /* Pixel extent of one State/UT on the drawn map. */
    function stateBox(lgd, scale, ox, oy) {
        var s = states.filter(function (st) { return st.lgd === lgd; })[0];
        if (!s) { return null; }
        var b = { x1: Infinity, y1: Infinity, x2: -Infinity, y2: -Infinity };
        s.rings.forEach(function (ring) {
            ring.forEach(function (pt) {
                var x = ox + (pt[0] - stateBounds.xmin) * scale;
                var y = oy + (stateBounds.ymax - pt[1]) * scale;
                if (x < b.x1) { b.x1 = x; }
                if (x > b.x2) { b.x2 = x; }
                if (y < b.y1) { b.y1 = y; }
                if (y > b.y2) { b.y2 = y; }
            });
        });
        return b;
    }

    function wrapText(text, maxChars) {
        if (!isFinite(maxChars) || text.length <= maxChars) { return [text]; }
        var lines = [], line = "";
        text.split(/\s+/).forEach(function (word) {
            if (line && (line + " " + word).length > maxChars) {
                lines.push(line);
                line = word;
            } else {
                line = line ? line + " " + word : word;
            }
        });
        if (line) { lines.push(line); }
        return lines;
    }

    /* Legend size at font size lfs; labels wrap so the box is at most maxW wide. */
    function legendLayout(items, title, lfs, maxW) {
        var L = { lfs: lfs, sw: lfs * 1.4, lpad: lfs * 0.8, gap: lfs * 0.6, lineH: lfs * 1.25, rowGap: lfs * 0.45 };
        var charW = lfs * 0.56;
        var textMax = maxW ? Math.floor(Math.max(charW * 10, maxW - L.lpad * 2 - L.sw - L.gap) / charW) : Infinity;
        var titleMax = maxW ? Math.floor(Math.max(charW * 10, maxW - L.lpad * 2) / (charW * 1.05)) : Infinity;
        L.titleLines = title ? wrapText(title, titleMax) : [];
        L.rows = items.map(function (it) {
            var lines = wrapText(it.text, textMax);
            return { color: it.color, lines: lines, h: Math.max(L.sw, lines.length * L.lineH) };
        });
        var textW = 0;
        L.rows.forEach(function (r) { r.lines.forEach(function (l) { textW = Math.max(textW, l.length * charW); }); });
        var titleW = 0;
        L.titleLines.forEach(function (l) { titleW = Math.max(titleW, l.length * charW * 1.05); });
        L.w = L.lpad * 2 + Math.max(L.sw + L.gap + textW, titleW);
        L.h = L.lpad * 2 + L.titleLines.length * L.lineH + (L.titleLines.length ? L.rowGap * 1.5 : 0)
            + L.rows.reduce(function (sum, r) { return sum + r.h; }, 0) + L.rowGap * Math.max(0, L.rows.length - 1);
        return L;
    }

    /* Legend in the sea between Tamil Nadu and Andaman & Nicobar, resting on the bottom of the map.
       Labels wrap to the width of that gap and the text shrinks until no State/UT is covered. */
    function placeInBay(items, title, baseLfs, scale, ox, oy, bottom, pad) {
        var tn = stateBox("33", scale, ox, oy);
        var an = stateBox("35", scale, ox, oy);
        var left = (tn ? tn.x2 : ox) + pad * 0.4;
        var right = (an ? an.x1 : left + 400) - pad * 0.4;
        var availW = Math.max(right - left, 80);
        var spot = null;
        for (var f = 1; f >= 0.549; f -= 0.05) {
            var L = legendLayout(items, title, baseLfs * f, availW);
            var x = left + Math.max(0, (availW - L.w) / 2);
            var y = bottom - L.h;
            spot = { legend: L, x: x, y: y };
            var rect = { x1: x - pad * 0.2, y1: y - pad * 0.2, x2: x + L.w + pad * 0.2, y2: y + L.h };
            if (L.w <= availW + 1 && !mapHitsRect(rect, scale, ox, oy)) { return spot; }
        }
        return spot;
    }

    /* Largest fit of the map in the box; when the legend sits on the map, the map is moved right and,
       if needed, shrunk until no State/UT boundary falls under the legend. */
    function placeMap(bw, bh, left, top, right, bottom, avoid) {
        var base = Math.min((right - left) / bw, (bottom - top) / bh);
        function hits(scale, ox, oy) { return mapHitsRect(avoid, scale, ox, oy); }
        var best = null;
        for (var k = 0; k <= 12; k++) {
            var scale = base * (1 - k * 0.04);
            var oy = top + ((bottom - top) - bh * scale) / 2;
            var centred = left + ((right - left) - bw * scale) / 2;
            if (!avoid) { return { scale: scale, ox: centred, oy: oy }; }
            var rightmost = right - bw * scale;
            var candidates = [centred, (centred + rightmost) / 2, rightmost];
            for (var c = 0; c < candidates.length; c++) {
                if (!hits(scale, candidates[c], oy)) { return { scale: scale, ox: candidates[c], oy: oy }; }
            }
            best = { scale: scale, ox: rightmost, oy: oy };
        }
        return best;
    }

    function buildSvg(res) {
        var sz = sizeOf(), W = sz.w, H = sz.h;
        var unit = Math.min(W, H);
        var pad = Math.round(unit * 0.035);
        var out = [];
        var bg = backgroundColor();
        var dark = isDark(bg);
        var titleColor = dark ? "#ffffff" : "#012c6f";
        var textColor = dark ? "#e5e7eb" : "#374151";
        var footColor = dark ? "#d1d5db" : "#4b5563";
        out.push('<svg xmlns="http://www.w3.org/2000/svg" width="' + W + '" height="' + H + '" viewBox="0 0 ' + W + ' ' + H + '" font-family="' + esc(FONT) + '">');
        out.push('<rect width="100%" height="100%" fill="' + bg + '"/>');

        var y = pad;
        if (config.title.trim()) {
            var tfs = fitFont(config.title, unit * 0.045, W - 2 * pad);
            y += tfs;
            out.push('<text x="' + W / 2 + '" y="' + y.toFixed(1) + '" text-anchor="middle" font-size="' + tfs.toFixed(1)
                + '" font-weight="700" fill="' + titleColor + '">' + esc(config.title.trim()) + '</text>');
            y += tfs * 0.35;
        }
        if (config.subtitle.trim()) {
            var sfs = fitFont(config.subtitle, unit * 0.026, W - 2 * pad);
            y += sfs * 1.1;
            out.push('<text x="' + W / 2 + '" y="' + y.toFixed(1) + '" text-anchor="middle" font-size="' + sfs.toFixed(1)
                + '" fill="' + textColor + '">' + esc(config.subtitle.trim()) + '</text>');
            y += sfs * 0.3;
        }

        var nfs = unit * 0.017;
        var footerH = nfs * 2;
        var mapTop = y + pad * 0.6;
        var mapBottom = H - pad - footerH;

        // Legend entries
        var items = [];
        config.groups.forEach(function (g, gi) {
            var label = g.label.trim() || "Group " + (gi + 1);
            items.push({ color: g.color, text: label + (config.showCounts ? " (" + res.counts[gi] + ")" : "") });
        });
        if (config.others.show) {
            var othersCount = states.filter(function (s) { return res.assign[s.lgd] === undefined; }).length;
            items.push({ color: config.others.color, text: (config.others.label.trim() || "Others") + (config.showCounts ? " (" + othersCount + ")" : "") });
        }
        var baseLfs = unit * 0.018;
        var legendTitle = config.legendTitle.trim();
        var pos = config.legendPos;
        var mapLeft = pad, mapRight = W - pad, legendX = pad, legendY = mapTop;
        var legend = legendLayout(items, legendTitle, baseLfs, pos === "right" ? W * 0.3 : W * 0.32);
        if (pos === "right") {
            mapRight = W - pad - legend.w - pad;
            legendX = W - pad - legend.w;
            legendY = mapTop + Math.max(0, (mapBottom - mapTop - legend.h) / 2);
        } else if (pos === "inside") {
            legendX = pad;
            legendY = mapBottom - legend.h;
        }

        // Map, scaled to fit while keeping the shape of India
        if (stateBounds) {
            var bw = stateBounds.xmax - stateBounds.xmin, bh = stateBounds.ymax - stateBounds.ymin;
            var avoid = pos === "inside" && items.length
                ? { x1: legendX - pad * 0.3, y1: legendY - pad * 0.3, x2: legendX + legend.w + pad * 0.3, y2: legendY + legend.h + pad * 0.3 }
                : null;
            var fitted = placeMap(bw, bh, mapLeft, mapTop, mapRight, mapBottom, avoid);
            var scale = fitted.scale, ox = fitted.ox, oy = fitted.oy;
            if (pos === "bay" && items.length) {
                var bay = placeInBay(items, legendTitle, baseLfs, scale, ox, oy, Math.min(mapBottom, oy + bh * scale), pad);
                legend = bay.legend;
                legendX = bay.x;
                legendY = bay.y;
            }
            var px = function (x) { return (ox + (x - stateBounds.xmin) * scale).toFixed(1); };
            var py = function (yy) { return (oy + (stateBounds.ymax - yy) * scale).toFixed(1); };
            var strokeW = Math.max(0.6, unit / 1400);
            out.push('<g stroke="#4b5563" stroke-width="' + strokeW.toFixed(2) + '" stroke-linejoin="round" fill-rule="evenodd">');
            states.forEach(function (s) {
                var gi = res.assign[s.lgd];
                var fill = gi !== undefined ? config.groups[gi].color : config.others.color;
                var d = s.rings.map(function (ring) {
                    return "M" + ring.map(function (pt) { return px(pt[0]) + " " + py(pt[1]); }).join("L") + "Z";
                }).join("");
                out.push('<path fill="' + esc(fill) + '" d="' + d + '"><title>' + esc(s.name + " (" + s.lgd + ")") + '</title></path>');
            });
            out.push('</g>');

            if (config.labels === "names") {
                var labFs = unit * 0.014;
                out.push('<g font-size="' + labFs.toFixed(1) + '" text-anchor="middle" fill="#111827" stroke="#ffffff" stroke-width="'
                    + (labFs * 0.22).toFixed(1) + '" paint-order="stroke" stroke-linejoin="round" font-weight="600">');
                states.forEach(function (s) {
                    if (!s.labelPoint) { return; }
                    var text = s.name;
                    if (s.labelSize * scale < text.length * labFs * 0.45) { return; }
                    out.push('<text x="' + px(s.labelPoint[0]) + '" y="' + (Number(py(s.labelPoint[1])) + labFs * 0.35).toFixed(1) + '">' + esc(text) + '</text>');
                });
                out.push('</g>');
            }
        }

        // Legend box
        if (items.length) {
            var L = legend;
            out.push('<g font-size="' + L.lfs.toFixed(1) + '" fill="#111827">');
            out.push('<rect x="' + legendX.toFixed(1) + '" y="' + legendY.toFixed(1) + '" width="' + L.w.toFixed(1) + '" height="' + L.h.toFixed(1)
                + '" rx="' + (L.lfs * 0.4).toFixed(1) + '" fill="#ffffff" fill-opacity="0.94" stroke="#9ca3af" stroke-width="1"/>');
            var ly = legendY + L.lpad;
            L.titleLines.forEach(function (line) {
                out.push('<text x="' + (legendX + L.lpad).toFixed(1) + '" y="' + (ly + L.lfs * 0.95).toFixed(1) + '" font-weight="700">' + esc(line) + '</text>');
                ly += L.lineH;
            });
            if (L.titleLines.length) { ly += L.rowGap * 1.5; }
            L.rows.forEach(function (row) {
                out.push('<rect x="' + (legendX + L.lpad).toFixed(1) + '" y="' + ly.toFixed(1) + '" width="' + L.sw.toFixed(1) + '" height="' + L.sw.toFixed(1)
                    + '" fill="' + esc(row.color) + '" stroke="#4b5563" stroke-width="1"/>');
                row.lines.forEach(function (line, li) {
                    var base = row.lines.length === 1 ? L.sw * 0.75 : L.lfs * 0.95 + li * L.lineH;
                    out.push('<text x="' + (legendX + L.lpad + L.sw + L.gap).toFixed(1) + '" y="' + (ly + base).toFixed(1) + '">' + esc(line) + '</text>');
                });
                ly += row.h + L.rowGap;
            });
            out.push('</g>');
        }

        // Side white space is trimmed symmetrically so the centred title stays centred.
        var cropX = 0, cropW = W;
        if (config.trim && stateBounds) {
            var cx = W / 2;
            var half = Math.max(cx - ox, ox + bw * scale - cx);
            if (items.length) { half = Math.max(half, cx - legendX, legendX + legend.w - cx); }
            if (config.title.trim()) { half = Math.max(half, config.title.trim().length * tfs * 0.56 / 2); }
            if (config.subtitle.trim()) { half = Math.max(half, config.subtitle.trim().length * sfs * 0.56 / 2); }
            half = Math.min(cx, half + pad);
            cropX = cx - half;
            cropW = half * 2;
        }
        out[0] = '<svg xmlns="http://www.w3.org/2000/svg" width="' + Math.round(cropW) + '" height="' + H + '" viewBox="'
            + cropX.toFixed(1) + ' 0 ' + cropW.toFixed(1) + ' ' + H + '" font-family="' + esc(FONT) + '">';
        out[1] = '<rect x="' + cropX.toFixed(1) + '" y="0" width="' + cropW.toFixed(1) + '" height="' + H + '" fill="' + bg + '"/>';
        lastSize = { w: Math.round(cropW), h: H };

        // Footer
        var dateText = "Generated on " + new Date().toLocaleDateString("en-GB").replace(/\//g, "-");
        var dateW = dateText.length * nfs * 0.56;
        out.push('<g font-size="' + nfs.toFixed(1) + '" fill="' + footColor + '">');
        if (config.note.trim()) {
            var noteFs = Math.min(nfs, fitFont(config.note, nfs, Math.max(cropW - dateW - pad * 3, cropW * 0.3)));
            out.push('<text x="' + (cropX + pad).toFixed(1) + '" y="' + (H - pad).toFixed(1) + '" font-size="' + noteFs.toFixed(1) + '">' + esc(config.note.trim()) + '</text>');
        }
        out.push('<text x="' + (cropX + cropW - pad).toFixed(1) + '" y="' + (H - pad).toFixed(1) + '" text-anchor="end">' + esc(dateText) + '</text>');
        out.push('</g>');

        out.push('</svg>');
        return out.join("");
    }

    /* ---------- Refresh ---------- */

    function scheduleRefresh() {
        clearTimeout(refreshTimer);
        refreshTimer = setTimeout(refresh, 250);
    }

    function refresh() {
        readForm();
        saveConfig();
        if (!states.length) { return; }
        var res = resolveGroups();
        var badges = document.querySelectorAll("#dpmGroups .dpm-g-count");
        Array.prototype.forEach.call(badges, function (b, i) {
            b.textContent = res.counts[i] + " State" + (res.counts[i] === 1 ? "" : "s") + "/UT" + (res.counts[i] === 1 ? "" : "s");
        });
        showWarnings(res);
        renderStateRows(res);
        currentSvg = buildSvg(res);
        $("dpmPreview").innerHTML = currentSvg;
    }

    /* ---------- Boundaries from BharatMaps ---------- */

    function ringArea(ring) {
        var a = 0;
        for (var i = 0, j = ring.length - 1; i < ring.length; j = i++) {
            a += (ring[j][0] + ring[i][0]) * (ring[j][1] - ring[i][1]);
        }
        return a / 2;
    }

    function ringCentroid(ring) {
        var a = 0, cx = 0, cy = 0;
        for (var i = 0, j = ring.length - 1; i < ring.length; j = i++) {
            var f = ring[j][0] * ring[i][1] - ring[i][0] * ring[j][1];
            a += f;
            cx += (ring[j][0] + ring[i][0]) * f;
            cy += (ring[j][1] + ring[i][1]) * f;
        }
        if (!a) { return ring[0]; }
        return [cx / (3 * a), cy / (3 * a)];
    }

    function loadStates() {
        if (typeof window.require !== "function") {
            $("dpmPreview").innerHTML = '<div class="dpm-status text-danger">Map library did not load. Please refresh the page.</div>';
            return;
        }
        window.require(["esri/tasks/QueryTask", "esri/tasks/query", "esri/SpatialReference"], function (QueryTask, Query, SpatialReference) {
            var q = new Query();
            q.where = "1=1";
            q.outFields = ["STNAME", "State_LGD"];
            q.returnGeometry = true;
            q.outSpatialReference = new SpatialReference(102100);
            q.maxAllowableOffset = 800;
            new QueryTask(STATE_LAYER_URL + "?Token=" + SERVICE_TOKEN).execute(q, function (result) {
                var b = { xmin: Infinity, ymin: Infinity, xmax: -Infinity, ymax: -Infinity };
                states = (result.features || []).filter(function (f) {
                    return f.geometry && f.geometry.rings && f.geometry.rings.length && f.attributes && f.attributes.State_LGD != null;
                }).map(function (f) {
                    var rings = f.geometry.rings;
                    var largest = null, largestArea = 0;
                    rings.forEach(function (r) {
                        r.forEach(function (pt) {
                            if (pt[0] < b.xmin) { b.xmin = pt[0]; }
                            if (pt[0] > b.xmax) { b.xmax = pt[0]; }
                            if (pt[1] < b.ymin) { b.ymin = pt[1]; }
                            if (pt[1] > b.ymax) { b.ymax = pt[1]; }
                        });
                        var a = Math.abs(ringArea(r));
                        if (a > largestArea) { largestArea = a; largest = r; }
                    });
                    return {
                        lgd: String(Number(f.attributes.State_LGD)),
                        name: displayName(f.attributes.STNAME),
                        rings: rings,
                        labelPoint: largest ? ringCentroid(largest) : null,
                        labelSize: Math.sqrt(largestArea)
                    };
                }).sort(function (x, y) { return x.name.localeCompare(y.name); });
                if (!states.length) {
                    $("dpmPreview").innerHTML = '<div class="dpm-status text-danger">BharatMaps returned no State/UT boundaries.</div>';
                    return;
                }
                stateBounds = b;
                ["dpmDownloadPng", "dpmDownloadSvg", "dpmCopyPng"].forEach(function (id) { $(id).disabled = false; });
                refresh();
            }, function () {
                $("dpmPreview").innerHTML = '<div class="dpm-status text-danger">Could not load State/UT boundaries from BharatMaps (mapservice.gov.in). '
                    + 'Check the internet connection and try again.</div>';
            });
        });
    }

    /* ---------- Export ---------- */

    function fileBase() {
        var slug = (config.title || "progress-map").toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "").slice(0, 60);
        return (slug || "progress-map") + "-" + new Date().toISOString().slice(0, 10);
    }

    function downloadBlob(blob, name) {
        var url = URL.createObjectURL(blob);
        var a = document.createElement("a");
        a.href = url;
        a.download = name;
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(function () { URL.revokeObjectURL(url); }, 2000);
    }

    function toPngBlob(callback) {
        refresh();
        var sz = lastSize || sizeOf();
        var url = URL.createObjectURL(new Blob([currentSvg], { type: "image/svg+xml;charset=utf-8" }));
        var img = new Image();
        img.onload = function () {
            var canvas = document.createElement("canvas");
            canvas.width = sz.w;
            canvas.height = sz.h;
            var ctx = canvas.getContext("2d");
            ctx.fillStyle = backgroundColor();
            ctx.fillRect(0, 0, sz.w, sz.h);
            ctx.drawImage(img, 0, 0, sz.w, sz.h);
            URL.revokeObjectURL(url);
            canvas.toBlob(callback, "image/png");
        };
        img.onerror = function () {
            URL.revokeObjectURL(url);
            showMessage("danger", "Could not create the image. Please try Download SVG instead.");
        };
        img.src = url;
    }

    $("dpmDownloadPng").addEventListener("click", function () {
        toPngBlob(function (blob) {
            if (blob) { downloadBlob(blob, fileBase() + ".png"); showMessage("success", "PNG downloaded."); }
        });
    });

    $("dpmDownloadSvg").addEventListener("click", function () {
        refresh();
        downloadBlob(new Blob([currentSvg], { type: "image/svg+xml;charset=utf-8" }), fileBase() + ".svg");
        showMessage("success", "SVG downloaded.");
    });

    $("dpmCopyPng").addEventListener("click", function () {
        if (!navigator.clipboard || typeof window.ClipboardItem !== "function") {
            showMessage("warning", "This browser cannot copy images. Use Download PNG instead.");
            return;
        }
        toPngBlob(function (blob) {
            if (!blob) { return; }
            navigator.clipboard.write([new window.ClipboardItem({ "image/png": blob })]).then(function () {
                showMessage("success", "Image copied. Paste it into your slide.");
            }, function () {
                showMessage("warning", "Copy was blocked by the browser. Use Download PNG instead.");
            });
        });
    });

    /* ---------- Settings file ---------- */

    $("dpmExportJson").addEventListener("click", function () {
        readForm();
        downloadBlob(new Blob([JSON.stringify(config, null, 2)], { type: "application/json" }), fileBase() + "-settings.json");
    });

    $("dpmImportJson").addEventListener("change", function () {
        var file = this.files && this.files[0];
        var input = this;
        if (!file) { return; }
        var reader = new FileReader();
        reader.onload = function () {
            try {
                var loaded = JSON.parse(reader.result);
                if (!loaded || !Array.isArray(loaded.groups)) { throw new Error("no groups"); }
                config = normaliseConfig(loaded);
                activeGroup = 0;
                fillForm();
                refresh();
                showMessage("success", "Settings loaded.");
            } catch (e) {
                showMessage("danger", "That file is not a saved progress map settings file.");
            }
            input.value = "";
        };
        reader.readAsText(file);
    });

    $("dpmReset").addEventListener("click", function () {
        if (!confirm("Clear all groups and go back to the default settings?")) { return; }
        config = defaultConfig();
        activeGroup = 0;
        fillForm();
        refresh();
    });

    /* ---------- Wiring ---------- */

    $("dpmAddGroup").addEventListener("click", function () {
        config.groups.push({ label: "", color: PALETTE[config.groups.length % PALETTE.length], codes: "" });
        activeGroup = config.groups.length - 1;
        renderGroupRows();
        var labels = document.querySelectorAll("#dpmGroups .dpm-g-label");
        if (labels.length) { labels[labels.length - 1].focus(); }
        scheduleRefresh();
    });

    $("dpmBackgroundReset").addEventListener("click", function () {
        $("dpmBackground").value = "#ffffff";
        scheduleRefresh();
    });

    ["dpmTitle", "dpmSubtitle", "dpmLegendTitle", "dpmNote", "dpmOthersLabel", "dpmOthersColor", "dpmBackground"].forEach(function (id) {
        $(id).addEventListener("input", scheduleRefresh);
    });
    ["dpmSize", "dpmLegendPos", "dpmLabels", "dpmShowCounts", "dpmOthersShow", "dpmTrim"].forEach(function (id) {
        $(id).addEventListener("change", scheduleRefresh);
    });
    $("dpmStateFilter").addEventListener("input", function () { if (states.length) { renderStateRows(resolveGroups()); } });
    $("dpmBulkApply").addEventListener("click", applyBulk);

    fillForm();
    loadStates();
})();
