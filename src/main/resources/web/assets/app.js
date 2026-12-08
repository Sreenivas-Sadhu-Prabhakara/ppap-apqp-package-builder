/* PPAP Package Builder — the local interface.
 *
 * Every rule lives in the Java domain behind /api; this file only draws the
 * answers. All user text goes in with textContent, never as markup. */
(function () {
  "use strict";

  var meta = null;      // /api/state: elements, levels, reasons, packages
  var pkg = null;       // the open package view
  var selected = 0;     // the element whose revisions are shown

  function el(tag, cls, text) {
    var n = document.createElement(tag);
    if (cls) n.className = cls;
    if (text !== undefined && text !== null) n.textContent = String(text);
    return n;
  }
  function byId(id) { return document.getElementById(id); }
  function clear(n) { while (n.firstChild) n.removeChild(n.firstChild); }
  function row(cells, header) {
    var tr = el("tr");
    cells.forEach(function (c) {
      var td = el(header ? "th" : "td");
      if (c instanceof Node) td.appendChild(c); else td.textContent = c == null ? "" : String(c);
      tr.appendChild(td);
    });
    return tr;
  }
  function chip(text, colour) { return el("span", "chip " + colour, text); }
  function button(text, onClick) { var b = el("button", "", text); b.type = "button"; b.addEventListener("click", onClick); return b; }

  function flash(msg, level) {
    var box = byId("flash");
    box.textContent = msg || "";
    if (level) box.setAttribute("data-level", level); else box.removeAttribute("data-level");
    box.hidden = !msg;
  }

  function api(method, path, body) {
    var opts = { method: method, headers: {} };
    if (body !== undefined) { opts.headers["Content-Type"] = "application/json"; opts.body = JSON.stringify(body); }
    return fetch(path, opts).then(function (r) {
      return r.json().then(function (j) {
        if (!r.ok) throw new Error(j && j.error ? j.error : "the tool returned " + r.status);
        return j;
      });
    });
  }
  function fail(e) { flash(e.message, "bad"); }
  function q(params) {
    return "?" + Object.keys(params).map(function (k) { return encodeURIComponent(k) + "=" + encodeURIComponent(params[k]); }).join("&");
  }
  function elementMeta(n) { return meta.elements[n - 1]; }

  /* ---------- package list ---------- */

  function loadState() {
    return api("GET", "/api/state").then(function (s) {
      meta = s;
      byId("data-file").textContent = s.dataFile;
      byId("s-date").value = s.today;
      fillSelects();
      drawPackages();
    });
  }

  function fillSelects() {
    var level = byId("h-level"), reason = byId("h-reason");
    if (level.options.length) return;
    meta.levels.forEach(function (l) { var o = el("option", "", "Level " + l.number); o.value = l.number; level.appendChild(o); });
    meta.reasons.forEach(function (r) { var o = el("option", "", r.label); o.value = r.code; reason.appendChild(o); });
    level.value = "3";
    level.addEventListener("change", describeLevel);
    describeLevel();
  }

  function describeLevel() {
    var n = Number(byId("h-level").value);
    var l = meta.levels.filter(function (x) { return x.number === n; })[0];
    byId("level-desc").textContent = l ? "Level " + n + ": " + l.description : "";
  }

  function drawPackages() {
    var t = byId("packages");
    clear(t);
    if (!meta.packages.length) {
      t.appendChild(row(["No packages yet. Start one for a part number and customer."]));
      return;
    }
    t.appendChild(row(["Customer", "Part number", "Change level", "Level", "Status", "Last submission", ""], true));
    meta.packages.forEach(function (p) {
      var status = p.ready ? chip("ready", "green") : chip(p.blockers + " blocker" + (p.blockers === 1 ? "" : "s"), "red");
      var tr = row([p.customer, p.partNumber + (p.partName ? " · " + p.partName : ""), p.changeLevel, p.level, status,
        p.lastSubmission || "—", button("Open", function () { openPackage(p.id); })]);
      if (pkg && pkg.id === p.id) tr.className = "sel";
      t.appendChild(tr);
    });
  }

  /* ---------- header form ---------- */

  var FIELDS = ["customer", "partNumber", "partName", "drawingNumber", "changeLevel", "level", "reason", "notes"];

  function showHeader(p) {
    byId("header-panel").hidden = false;
    byId("header-title").textContent = p ? "Package " + p.id + " — " + p.partNumber : "New package";
    byId("delete-package").hidden = !p;
    FIELDS.forEach(function (f) { byId("h-" + f).value = p ? p[f] : (f === "level" ? "3" : f === "reason" ? "INITIAL" : ""); });
    describeLevel();
  }

  function headerBody() {
    var b = {};
    FIELDS.forEach(function (f) { b[f] = byId("h-" + f).value; });
    b.level = Number(b.level);
    return b;
  }

  byId("new-package").addEventListener("click", function () {
    pkg = null; selected = 0;
    byId("package-panel").hidden = true;
    showHeader(null);
    drawPackages();
    byId("h-customer").focus();
  });

  byId("header-form").addEventListener("submit", function (ev) {
    ev.preventDefault();
    var req = pkg ? api("PUT", "/api/package" + q({ id: pkg.id }), headerBody()) : api("POST", "/api/package", headerBody());
    req.then(function (v) { flash("Package saved.", "ok"); show(v); return loadState(); }).catch(fail);
  });

  byId("delete-package").addEventListener("click", function () {
    if (!pkg || !window.confirm("Delete package " + pkg.id + " (" + pkg.partNumber + ") and all its revision history?")) return;
    api("DELETE", "/api/package" + q({ id: pkg.id })).then(function () {
      pkg = null; selected = 0;
      byId("package-panel").hidden = true; byId("header-panel").hidden = true;
      flash("Package deleted.", "ok");
      return loadState();
    }).catch(fail);
  });

  /* ---------- one package ---------- */

  function openPackage(id) {
    selected = 0;
    api("GET", "/api/package" + q({ id: id })).then(function (v) { flash(""); show(v); drawPackages(); }).catch(fail);
  }

  function show(v) {
    pkg = v;
    showHeader(v);
    byId("package-panel").hidden = false;
    drawVerdict(); drawElements(); drawElement(); drawFindings(); drawSubmissions();
    byId("open-index").href = "/api/index.html" + q({ id: v.id });
    byId("csv-index").href = "/api/index.csv" + q({ id: v.id });
  }

  // After a change: redraw the package and refresh the list's status column.
  function update(promise, message) {
    return promise.then(function (v) { flash(message, "ok"); show(v); return loadState(); }).catch(fail);
  }

  function drawVerdict() {
    var box = byId("verdict");
    clear(box);
    box.className = "result-primary " + (pkg.ready ? "verdict-ok" : "verdict-bad");
    box.appendChild(el("div", "k", "Package " + pkg.id + " · level " + pkg.level + " · change level " + (pkg.changeLevel || "?")));
    box.appendChild(el("div", "v", pkg.ready ? "Complete — ready to submit" : "Not ready — " + pkg.blockers + " blocker" + (pkg.blockers === 1 ? "" : "s")));
    box.appendChild(el("div", "sub", pkg.warnings + " warning" + (pkg.warnings === 1 ? "" : "s") + " · " +
      pkg.index.filter(function (r) { return r.tab > 0; }).length + " items to submit, " +
      pkg.index.filter(function (r) { return r.requirement === "R"; }).length + " retained at your site"));
  }

  function findingsFor(n) {
    return pkg.findings.filter(function (f) { return f.element === n; });
  }

  function drawElements() {
    var t = byId("elements");
    clear(t);
    t.appendChild(row(["#", "Element", "Req.", "Current rev", "Dated", "Change level", "Status", ""], true));
    pkg.status.forEach(function (s) {
      var m = elementMeta(s.element), cur = s.current;
      var fs = findingsFor(s.element);
      var blockers = fs.filter(function (f) { return f.severity === "BLOCKER"; }).length;
      var status = s.requirement === "N/A" ? chip("n/a", "grey")
        : blockers ? chip("blocked", "red") : fs.length ? chip("check", "amber") : chip("ok", "green");
      var req = s.requirement + (s.requirement !== s["default"] && s.requirement !== "N/A" ? " (override)" : "");
      var tr = row([s.element, m.title, req, cur ? cur.rev : "—", cur ? cur.date : "", cur ? cur.changeLevel : "", status,
        button("Revisions", function () { selected = s.element; drawElements(); drawElement(); })]);
      var cls = [];
      if (s.requirement === "N/A") cls.push("na");
      if (s.element === selected) cls.push("sel");
      tr.className = cls.join(" ");
      t.appendChild(tr);
    });
  }

  function drawElement() {
    var panel = byId("element-panel");
    if (!selected) { panel.hidden = true; return; }
    panel.hidden = false;
    var m = elementMeta(selected);
    var file = pkg.elements[selected - 1];
    var st = pkg.status[selected - 1];
    byId("el-title").textContent = "Element " + m.number + " · " + m.title;
    byId("el-condition").textContent = (m.conditional ? "Conditional: applies " + m.condition + ". " : "Applies to every part. ") +
      "Level " + pkg.level + " default: " + st["default"] + ". Defaults across levels 1–5: " + m.byLevel.join(" ") + ".";

    var t = byId("revisions");
    clear(t);
    if (!file.revisions.length) {
      t.appendChild(row(["No revisions recorded."]));
    } else {
      t.appendChild(row(["Rev", "Dated", "Change level", "Kept at", "By", "State", ""], true));
      var current = st.current ? st.current.rev : null;
      file.revisions.slice().reverse().forEach(function (r) {
        var state = !r.released ? chip("draft", "amber") : r.rev === current ? chip("current", "green") : chip("superseded", "grey");
        var acts = el("span");
        if (!r.released) {
          acts.appendChild(button("Release", function () {
            update(api("POST", "/api/release" + q({ id: pkg.id, element: selected, rev: r.rev })), "Revision " + r.rev + " released.");
          }));
          acts.appendChild(document.createTextNode(" "));
          acts.appendChild(button("Discard", function () {
            update(api("DELETE", "/api/revision" + q({ id: pkg.id, element: selected, rev: r.rev })), "Draft " + r.rev + " discarded.");
          }));
        }
        t.appendChild(row([r.rev, r.date, r.changeLevel, r.reference, r.author, state, acts]));
      });
    }

    byId("r-changeLevel").value = pkg.changeLevel;
    if (!byId("r-date").value) byId("r-date").value = meta.today;
    byId("e-override").value = file.override;
    byId("e-na").checked = file.notApplicable;
    byId("e-na").disabled = !m.conditional;
    byId("e-naReason").value = file.naReason;
    byId("e-naReason").disabled = !m.conditional;
  }

  byId("rev-form").addEventListener("submit", function (ev) {
    ev.preventDefault();
    var body = {
      rev: byId("r-rev").value, date: byId("r-date").value, changeLevel: byId("r-changeLevel").value,
      reference: byId("r-reference").value, author: byId("r-author").value, released: byId("r-released").checked
    };
    update(api("POST", "/api/revision" + q({ id: pkg.id, element: selected }), body), "Revision " + body.rev + " added.")
      .then(function () { byId("r-rev").value = ""; byId("r-reference").value = ""; });
  });

  byId("el-form").addEventListener("submit", function (ev) {
    ev.preventDefault();
    var body = { override: byId("e-override").value, notApplicable: byId("e-na").checked, naReason: byId("e-naReason").value };
    update(api("PUT", "/api/element" + q({ id: pkg.id, element: selected }), body), "Requirement saved.");
  });

  function drawFindings() {
    var ul = byId("findings");
    clear(ul);
    if (!pkg.findings.length) { ul.appendChild(el("li", "", "No findings: every applicable element has a released revision at this change level.")); return; }
    pkg.findings.forEach(function (f) {
      var li = el("li", f.severity === "BLOCKER" ? "bad" : "warn");
      li.appendChild(el("strong", "", f.severity.toLowerCase()));
      li.appendChild(document.createTextNode((f.element ? "Element " + f.element + ": " : "") + f.message));
      ul.appendChild(li);
    });
  }

  /* ---------- submissions ---------- */

  byId("sub-form").addEventListener("submit", function (ev) {
    ev.preventDefault();
    update(api("POST", "/api/submission" + q({ id: pkg.id }), { date: byId("s-date").value }), "Submission recorded.");
  });

  var DISPOSITIONS = [["PENDING", "Awaiting customer"], ["APPROVED", "Approved"], ["INTERIM", "Interim approval"], ["REJECTED", "Rejected"]];

  function drawSubmissions() {
    var box = byId("submissions");
    clear(box);
    byId("sub-save").disabled = !pkg.ready;
    if (!pkg.submissions.length) { box.appendChild(el("p", "hint", "Nothing submitted yet.")); return; }
    pkg.submissions.slice().reverse().forEach(function (s) {
      var card = el("div", "subcard");
      var colour = s.disposition === "APPROVED" ? "green" : s.disposition === "REJECTED" ? "red" : "amber";
      var label = DISPOSITIONS.filter(function (d) { return d[0] === s.disposition; })[0][1];
      var head = el("div");
      head.appendChild(el("strong", "", "Submission " + s.number + " · " + s.date + " · level " + s.level + " · change level " + s.changeLevel + " "));
      head.appendChild(chip(label + (s.dispositionDate ? " " + s.dispositionDate : ""), colour));
      card.appendChild(head);
      if (s.dispositionNote) card.appendChild(el("p", "hint", s.dispositionNote));

      var form = el("div", "row");
      var sel = el("select");
      sel.setAttribute("aria-label", "Disposition of submission " + s.number);
      DISPOSITIONS.forEach(function (d) { var o = el("option", "", d[1]); o.value = d[0]; sel.appendChild(o); });
      sel.value = s.disposition;
      var date = el("input"); date.type = "date"; date.value = s.dispositionDate || meta.today;
      date.setAttribute("aria-label", "Disposition date");
      var note = el("input"); note.type = "text"; note.placeholder = "Customer's note"; note.value = s.dispositionNote;
      note.setAttribute("aria-label", "Disposition note");
      form.appendChild(sel); form.appendChild(date); form.appendChild(note);
      form.appendChild(button("Save disposition", function () {
        update(api("PUT", "/api/disposition" + q({ id: pkg.id, n: s.number }), { disposition: sel.value, date: date.value, note: note.value }),
          "Disposition saved.");
      }));
      card.appendChild(form);

      var det = el("details");
      det.appendChild(el("summary", "", "What went out"));
      var t = el("table", "board");
      t.appendChild(row(["#", "Element", "Req.", "Rev", "Dated", "Change level", "Kept at"], true));
      s.entries.forEach(function (e) {
        t.appendChild(row([e.element, elementMeta(e.element).title, e.requirement, e.rev, e.revDate, e.changeLevel, e.reference]));
      });
      det.appendChild(t);
      card.appendChild(det);
      box.appendChild(card);
    });
  }

  loadState().catch(fail);
})();
