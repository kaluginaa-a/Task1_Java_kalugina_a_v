package ru.vsu.cs.kalugina_a_v.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ru.vsu.cs.kalugina_a_v.api.BattlefieldApi;
import ru.vsu.cs.kalugina_a_v.data.JdbcBattlefieldRepository;
import ru.vsu.cs.kalugina_a_v.models.*;
import ru.vsu.cs.kalugina_a_v.service.BattlefieldService;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.Instant;
import java.util.*;

@WebServlet("/battlefield/*")
public class BattlefieldServlet extends HttpServlet {

    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private JdbcBattlefieldRepository repo;
    private BattlefieldApi battlefield;

    private int width = 20;
    private int height = 10;

    @Override
    public void init() throws ServletException {
        try {
            repo = new JdbcBattlefieldRepository();
            battlefield = new BattlefieldService(repo, width, height);
        } catch (Exception e) {
            throw new ServletException("Не удалось инициализировать BattlefieldService", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = normalizePath(req.getPathInfo());

        if (path.equals("/") || path.isEmpty()) {
            renderHtmlPage(req, resp);
            return;
        }

        switch (path) {
            case "/state" -> writeJson(resp, 200, Map.of(
                    "width", battlefield.getWidth(),
                    "height", battlefield.getHeight(),
                    "ascii", battlefield.renderToAscii(),
                    "generatedAt", Instant.now().toString()
            ));

            case "/units" -> writeJson(resp, 200, battlefield.getUnits().stream().map(this::unitToDto).toList());

            case "/objects" -> writeJson(resp, 200, battlefield.getObjects().stream().map(this::objToDto).toList());

            default -> writeJson(resp, 404, Map.of(
                    "error", "Not Found",
                    "message", "Нет такого эндпоинта: GET " + req.getRequestURI()
            ));
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = normalizePath(req.getPathInfo());

        try {
            switch (path) {

                case "/unit" -> {
                    UnitCreateRequest body = mapper.readValue(req.getInputStream(), UnitCreateRequest.class);
                    validateUnit(body);

                    Unit unit = new Unit(
                            body.name,
                            new Position(body.x, body.y),
                            new Size(body.w, body.h),
                            body.hp, body.speed, body.range, body.damage
                    );

                    String id = battlefield.addUnit(unit);
                    writeJson(resp, 201, Map.of("status", "ok", "id", id));
                }

                case "/object" -> {
                    ObjectCreateRequest body = mapper.readValue(req.getInputStream(), ObjectCreateRequest.class);
                    validateObject(body);

                    StaticObject obj = new StaticObject(
                            body.type,
                            new Position(body.x, body.y),
                            new Size(body.w, body.h),
                            body.destructible,
                            body.hp
                    );

                    String id = battlefield.addObject(obj);
                    writeJson(resp, 201, Map.of("status", "ok", "id", id));
                }

                case "/move" -> {
                    MoveRequest body = mapper.readValue(req.getInputStream(), MoveRequest.class);
                    if (body.unitId == null || body.unitId.isBlank())
                        throw new IllegalArgumentException("unitId обязателен");
                    if (body.dir == null || body.dir.isBlank())
                        throw new IllegalArgumentException("dir обязателен (например N/E/S/W)");
                    if (body.cells < 1) body.cells = 1;

                    Direction dir = Direction.valueOf(body.dir);
                    boolean ok = battlefield.moveUnit(body.unitId, dir, body.cells);

                    writeJson(resp, ok ? 200 : 404, Map.of("status", ok ? "ok" : "not_found"));
                }

                case "/shoot" -> {
                    ShootRequest body = mapper.readValue(req.getInputStream(), ShootRequest.class);
                    if (body.unitId == null || body.unitId.isBlank())
                        throw new IllegalArgumentException("unitId обязателен");
                    if (body.dir == null || body.dir.isBlank())
                        throw new IllegalArgumentException("dir обязателен (например N/E/S/W)");

                    Direction dir = Direction.valueOf(body.dir);
                    boolean ok = battlefield.shoot(body.unitId, dir);

                    writeJson(resp, ok ? 200 : 404, Map.of("status", ok ? "ok" : "not_found"));
                }

                case "/reset" -> {
                    repo.reset(this.width, this.height);
                    resetService();
                    writeJson(resp, 200, Map.of("status", "ok", "message", "Поле пересоздано"));
                }

                case "/config" -> {
                    ConfigRequest body = mapper.readValue(req.getInputStream(), ConfigRequest.class);

                    if (body.width == null || body.height == null || body.width < 1 || body.height < 1)
                        throw new IllegalArgumentException("width и height должны быть >= 1");
                    if (body.width > 200 || body.height > 200)
                        throw new IllegalArgumentException("Максимум 200x200");

                    this.width = body.width;
                    this.height = body.height;

                    repo.reset(this.width, this.height);

                    resetService();

                    writeJson(resp, 200, Map.of(
                            "status", "ok",
                            "message", "Конфигурация применена",
                            "width", battlefield.getWidth(),
                            "height", battlefield.getHeight()
                    ));
                }

                default -> writeJson(resp, 404, Map.of(
                        "error", "Not Found",
                        "message", "Нет такого эндпоинта: POST " + req.getRequestURI()
                ));
            }

        } catch (IllegalArgumentException e) {
            writeJson(resp, 400, Map.of("error", "Bad Request", "message", e.getMessage()));
        } catch (Exception e) {
            writeJson(resp, 500, Map.of("error", "Server Error", "message", e.getMessage()));
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = normalizePath(req.getPathInfo());

        if (path.startsWith("/entity/")) {
            String id = path.substring("/entity/".length());
            boolean ok = battlefield.removeEntityById(id);
            writeJson(resp, ok ? 200 : 404, Map.of("status", ok ? "ok" : "not_found"));
            return;
        }

        writeJson(resp, 404, Map.of("error", "Not Found", "message", "Нет такого эндпоинта: DELETE " + req.getRequestURI()));
    }

    private void renderHtmlPage(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("text/html; charset=UTF-8");

        String base = req.getContextPath() + req.getServletPath();

        String html = """
                <!DOCTYPE html>
                <html lang="ru">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1">
                    <title>Поле боя</title>
                    <style>
                        body {
                            font-family: system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
                            background: #0f172a;
                            color: #e5e7eb;
                            margin: 0;
                            padding: 40px;
                        }
                        .page {
                            max-width: 980px;
                            margin: 0 auto;
                            background: #020617;
                            border-radius: 16px;
                            padding: 24px 28px 32px;
                            box-shadow: 0 24px 60px rgba(15,23,42,0.7);
                            border: 1px solid rgba(148,163,184,0.35);
                        }
                        h1 { margin: 0 0 10px; font-size: 26px; }
                        .row { display:flex; flex-wrap:wrap; gap:10px; align-items:center; margin-bottom:14px; }
                        .grid {
                            display: inline-block;
                            padding: 16px 18px;
                            background: radial-gradient(circle at top left, #1f2937, #020617);
                            border-radius: 12px;
                            font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, "Liberation Mono", "Courier New", monospace;
                            line-height: 1.2;
                            font-size: 14px;
                            letter-spacing: 0.15em;
                            border: 1px solid rgba(55,65,81,0.9);
                            overflow: auto;
                            max-width: 100%%;
                        }
                        button {
                            background: #1f2937;
                            border: 1px solid rgba(148,163,184,0.35);
                            color: #e5e7eb;
                            border-radius: 10px;
                            padding: 8px 12px;
                            cursor: pointer;
                        }
                        button:hover { filter: brightness(1.1); }
                        input, select {
                            padding: 8px 10px;
                            border-radius: 10px;
                            border: 1px solid rgba(148,163,184,0.35);
                            background: #0b1220;
                            color: #e5e7eb;
                        }
                        input[type="number"] { width: 80px; }
                        .status { color:#9ca3af; }
                        .legend { margin-top: 18px; font-size: 13px; color: #9ca3af; }
                        .legend-code { font-weight:700; color:#e5e7eb; display:inline-block; min-width:1.6em; text-align:center; }
                        .small { font-size: 12px; color:#9ca3af; }
                    </style>
                </head>
                <body>
                <main class="page">
                    <h1>Поле боя</h1>

                    <div class="row">
                        <button id="btnRefresh">Обновить</button>
                        <button id="btnReset">Reset</button>
                        <span>W:</span><input id="w" type="number" min="1" max="200" value="20">
                        <span>H:</span><input id="h" type="number" min="1" max="200" value="10">
                        <button id="btnApply">Применить размер</button>
                        <span class="status" id="status"></span>
                    </div>

                    <div class="row">
                        <button id="btnSpawnUnit">+ Юнит (U)</button>
                        <button id="btnSpawnObj">+ Объект (#)</button>

                        <span class="small">Юнит:</span>
                        <select id="unitSelect"></select>

                        <span class="small">Move:</span>
                        <button data-move="N">↑</button>
                        <button data-move="W">←</button>
                        <button data-move="S">↓</button>
                        <button data-move="E">→</button>
                        <input id="moveCells" type="number" min="1" max="20" value="1">

                        <span class="small">Shoot:</span>
                        <button data-shoot="N">↑</button>
                        <button data-shoot="W">←</button>
                        <button data-shoot="S">↓</button>
                        <button data-shoot="E">→</button>

                        <span class="small">Delete id:</span>
                        <input id="delId" placeholder="id">
                        <button id="btnDelete">Удалить</button>
                    </div>

                    <div class="grid"><pre id="ascii">Загрузка...</pre></div>

                    <div class="legend">
                        <div>Условные обозначения:</div>
                        <span><span class="legend-code">U</span>&nbsp;— юнит</span>
                        <span><span class="legend-code">#</span>&nbsp;— объект</span>
                        <span><span class="legend-code">.</span>&nbsp;— пустая клетка</span>
                    </div>
                </main>

                <script>
                    const BASE = __BASE__;

                    const asciiEl = document.getElementById('ascii');
                    const statusEl = document.getElementById('status');
                    const wEl = document.getElementById('w');
                    const hEl = document.getElementById('h');
                    const unitSelect = document.getElementById('unitSelect');

                    function setStatus(t) { statusEl.textContent = t || ''; }

                    async function jget(path) {
                        const r = await fetch(BASE + path, { headers: { 'Accept': 'application/json' }});
                        const data = await r.json().catch(() => ({}));
                        if (!r.ok) throw new Error(data.message || data.error || ('HTTP ' + r.status));
                        return data;
                    }

                    async function jpost(path, body) {
                        const r = await fetch(BASE + path, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
                            body: JSON.stringify(body ?? {})
                        });
                        const data = await r.json().catch(() => ({}));
                        if (!r.ok) throw new Error(data.message || data.error || ('HTTP ' + r.status));
                        return data;
                    }

                    async function jdel(path) {
                        const r = await fetch(BASE + path, { method: 'DELETE', headers: { 'Accept': 'application/json' }});
                        const data = await r.json().catch(() => ({}));
                        if (!r.ok) throw new Error(data.message || data.error || ('HTTP ' + r.status));
                        return data;
                    }

                    function randInt(min, max) {
                        return Math.floor(Math.random() * (max - min + 1)) + min;
                    }

                    async function loadState() {
                        const st = await jget('/state');
                        asciiEl.textContent = st.ascii ?? '(нет данных)';
                        wEl.value = st.width ?? wEl.value;
                        hEl.value = st.height ?? hEl.value;
                    }

                    async function loadUnits() {
                        const units = await jget('/units');
                        unitSelect.innerHTML = '';
                        for (const u of units) {
                            if (u.alive === false) continue;
                            const opt = document.createElement('option');
                            opt.value = u.id;
                            opt.textContent = u.id + (u.name ? (' (' + u.name + ')') : '');
                            unitSelect.appendChild(opt);
                        }
                    }

                    async function refreshAll(msg='ok') {
                        await loadState();
                        await loadUnits();
                        setStatus(msg);
                    }

                    document.getElementById('btnRefresh').addEventListener('click', () => refreshAll('ok'));

                    document.getElementById('btnReset').addEventListener('click', async () => {
                        try { setStatus('...'); await jpost('/reset'); await refreshAll('reset'); }
                        catch(e){ setStatus(e.message); }
                    });

                    document.getElementById('btnApply').addEventListener('click', async () => {
                        try {
                            setStatus('...');
                            await jpost('/config', { width: Number(wEl.value), height: Number(hEl.value) });
                            await refreshAll('applied');
                        } catch(e){ setStatus(e.message); }
                    });

                    document.getElementById('btnSpawnUnit').addEventListener('click', async () => {
                        try {
                            setStatus('...');
                            const W = Number(wEl.value), H = Number(hEl.value);

                            const body = {
                                name: 'soldier',
                                x: randInt(0, Math.max(0, W-1)),
                                y: randInt(0, Math.max(0, H-1)),
                                w: 1, h: 1,
                                hp: 10, speed: 3, range: 6, damage: 3
                            };

                            await jpost('/unit', body);
                            await refreshAll('unit added');
                        } catch(e){ setStatus(e.message); }
                    });

                    document.getElementById('btnSpawnObj').addEventListener('click', async () => {
                        try {
                            setStatus('...');
                            const W = Number(wEl.value), H = Number(hEl.value);

                            const body = {
                                type: 'box',
                                x: randInt(0, Math.max(0, W-1)),
                                y: randInt(0, Math.max(0, H-1)),
                                w: 1, h: 1,
                                destructible: true,
                                hp: 8
                            };

                            await jpost('/object', body);
                            await refreshAll('object added');
                        } catch(e){ setStatus(e.message); }
                    });

                    document.querySelectorAll('button[data-move]').forEach(btn => {
                        btn.addEventListener('click', async () => {
                            try {
                                const unitId = unitSelect.value;
                                if (!unitId) { setStatus('нет юнитов'); return; }
                                setStatus('...');
                                await jpost('/move', {
                                    unitId,
                                    dir: btn.getAttribute('data-move'),
                                    cells: Number(document.getElementById('moveCells').value || 1)
                                });
                                await refreshAll('moved');
                            } catch(e){ setStatus(e.message); }
                        });
                    });

                    document.querySelectorAll('button[data-shoot]').forEach(btn => {
                        btn.addEventListener('click', async () => {
                            try {
                                const unitId = unitSelect.value;
                                if (!unitId) { setStatus('нет юнитов'); return; }
                                setStatus('...');
                                await jpost('/shoot', {
                                    unitId,
                                    dir: btn.getAttribute('data-shoot')
                                });
                                await refreshAll('shot');
                            } catch(e){ setStatus(e.message); }
                        });
                    });

                    document.getElementById('btnDelete').addEventListener('click', async () => {
                        try {
                            const id = document.getElementById('delId').value.trim();
                            if (!id) { setStatus('введи id'); return; }
                            setStatus('...');
                            await jdel('/entity/' + encodeURIComponent(id));
                            await refreshAll('deleted');
                        } catch(e){ setStatus(e.message); }
                    });

                    refreshAll('ok');
                </script>
                </body>
                </html>
                """;

        html = html.replace("__BASE__", toJsString(base));
        PrintWriter out = resp.getWriter();
        out.println(html);
    }

    private Map<String, Object> unitToDto(Unit u) {
        return Map.ofEntries(
                Map.entry("id", getEntityId(u)),
                Map.entry("name", u.name),
                Map.entry("x", u.topLeft.x),
                Map.entry("y", u.topLeft.y),
                Map.entry("w", u.size.w),
                Map.entry("h", u.size.h),
                Map.entry("hp", u.hp),
                Map.entry("speed", u.speed),
                Map.entry("range", u.range),
                Map.entry("damage", u.damage),
                Map.entry("alive", u.alive)
        );
    }


    private Map<String, Object> objToDto(StaticObject o) {
        return Map.of(
                "id", getEntityId(o),
                "type", o.type,
                "x", o.topLeft.x,
                "y", o.topLeft.y,
                "w", o.size.w,
                "h", o.size.h,
                "destructible", o.destructible,
                "hp", o.hp
        );
    }

    private String getEntityId(Entity e) {
        return e.id;
    }


    private void resetService() throws IOException {
        try {
            battlefield = new BattlefieldService(repo, width, height);
        } catch (Exception e) {
            throw new IOException("Не удалось пересоздать BattlefieldService", e);
        }
    }

    private void writeJson(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("application/json; charset=UTF-8");
        mapper.writeValue(resp.getWriter(), payload);
    }

    private String normalizePath(String pathInfo) {
        if (pathInfo == null || pathInfo.isBlank()) return "/";
        return pathInfo.startsWith("/") ? pathInfo : "/" + pathInfo;
    }

    private String toJsString(String s) {
        String esc = s.replace("\\", "\\\\").replace("\"", "\\\"");
        return "\"" + esc + "\"";
    }


    private void validateUnit(UnitCreateRequest b) {
        if (b.name == null || b.name.isBlank()) throw new IllegalArgumentException("name обязателен");
        if (b.w < 1 || b.h < 1) throw new IllegalArgumentException("w/h должны быть >= 1");
        if (b.hp < 1) throw new IllegalArgumentException("hp должен быть >= 1");
        if (b.speed < 0) throw new IllegalArgumentException("speed должен быть >= 0");
        if (b.range < 0) throw new IllegalArgumentException("range должен быть >= 0");
        if (b.damage < 0) throw new IllegalArgumentException("damage должен быть >= 0");
    }

    private void validateObject(ObjectCreateRequest b) {
        if (b.type == null || b.type.isBlank()) throw new IllegalArgumentException("type обязателен");
        if (b.w < 1 || b.h < 1) throw new IllegalArgumentException("w/h должны быть >= 1");
        if (b.hp < 0) throw new IllegalArgumentException("hp должен быть >= 0");
    }


    public static class ConfigRequest {
        public Integer width;
        public Integer height;
        public ConfigRequest() {}
    }

    public static class UnitCreateRequest {
        public String name;
        public int x, y;
        public int w, h;
        public int hp, speed, range, damage;
        public UnitCreateRequest() {}
    }

    public static class ObjectCreateRequest {
        public String type;
        public int x, y;
        public int w, h;
        public boolean destructible;
        public int hp;
        public ObjectCreateRequest() {}
    }

    public static class MoveRequest {
        public String unitId;
        public String dir;
        public int cells;
        public MoveRequest() {}
    }

    public static class ShootRequest {
        public String unitId;
        public String dir;
        public ShootRequest() {}
    }
}
