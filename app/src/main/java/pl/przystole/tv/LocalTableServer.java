package pl.przystole.tv;

import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static pl.przystole.tv.Game.fields;

/** One authoritative table. Clients receive only a projection for their own seat. */
final class LocalTableServer implements Closeable {
    interface Assets { InputStream open(String name) throws IOException; }
    interface Address { String ipv4(); }
    interface TurnListener { void announce(String name, boolean makao, String effect); }
    final String hostKey = Table.secret();
    private final ServerSocket listener;
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(2, 8, 20, TimeUnit.SECONDS, new ArrayBlockingQueue<Runnable>(24));
    private final ScheduledExecutorService botClock = Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "przy-stole-bot"));
    private static final long BOT_DELAY_MS = 1150;
    private final Map<String,byte[]> assets = new HashMap<>();
    private final File save;
    private final Address address;
    private volatile boolean open = true;
    private Table table;
    private TurnListener turnListener;
    private String resumedEffect;
    LocalTableServer(File save, Assets files, Address address, int port) throws IOException {
        this.save = save; this.address = address;
        table = save.isFile() ? decode(Files.readAllBytes(save.toPath())) : new Table();
        if (table.game instanceof Makao) {
            Makao game = (Makao)table.game;
            if (game.migrate(table)) {
                table.version++;
                if (game.effectVersion == table.version) resumedEffect = game.effect;
                saveTable(table);
            }
        }
        for (String file : new String[]{"index.html","app.js","style.css","tv-table.js","tv-table.css","stage.js","extra-games.js","guide.js","qr.js",
                "display.ttf","body.ttf","bold.ttf","remik.webp","tysiac.webp","makao.webp","kanasta.webp","gracze.webp","studio.webp",
                "companion.js","prowadzacy.glb","prowadzacy.webp"}) {
            try (InputStream input = files.open(file)) { assets.put(file, readAll(input)); }
        }
        listener = new ServerSocket();
        try {
            listener.setReuseAddress(true);
            try { listener.bind(new InetSocketAddress(port)); }
            catch (BindException busy) { listener.bind(new InetSocketAddress(0)); }
        } catch (IOException e) { listener.close(); throw e; }
    }
    int port() { return listener.getLocalPort(); }
    String localHostUrl() { return "http://127.0.0.1:" + port() + "/tv#" + hostKey; }
    void start() { start(name -> {}); }
    void start(Consumer<String> listener) { start((name, makao, effect) -> listener.accept(name)); }
    synchronized void start(TurnListener turnListener) {
        this.turnListener = turnListener;
        if (resumedEffect != null) {
            turnListener.announce(table.names.get(table.game.turn), false, resumedEffect);
            resumedEffect = null;
        } else notifyTurn(null);
        scheduleBot(table, BOT_DELAY_MS);
        new Thread(() -> {
            while (open) {
                try {
                    final Socket s = listener.accept();
                    try { workers.execute(() -> serve(s)); }
                    catch (RejectedExecutionException full) { s.close(); }
                } catch (IOException e) { if (!open) return; }
            }
        }, "przy-stole-lan").start();
    }
    @Override public synchronized void close() {
        open = false;
        try { listener.close(); } catch (IOException ignored) { }
        botClock.shutdownNow();
        workers.shutdownNow();
    }
    private static byte[] readAll(InputStream input) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = input.read(buf)) != -1) data.write(buf, 0, n);
        return data.toByteArray();
    }
    private static byte[] encode(Table s) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (ObjectOutputStream stream = new ObjectOutputStream(b)) { stream.writeObject(s); }
        return b.toByteArray();
    }
    private static Table decode(byte[] b) throws IOException {
        try (ObjectInputStream stream = new ObjectInputStream(new ByteArrayInputStream(b))) { return (Table)stream.readObject(); }
        catch (ClassNotFoundException | ClassCastException e) { throw new IOException("Nie udało się odczytać zapisu gry.",e); }
    }
    private void saveTable(Table next) throws IOException {
        File tmp = new File(save.getParentFile(), save.getName() + ".new");
        try (FileOutputStream stream = new FileOutputStream(tmp)) { stream.write(encode(next)); stream.getFD().sync(); }
        try { Files.move(tmp.toPath(), save.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
        catch (AtomicMoveNotSupportedException e) { Files.move(tmp.toPath(), save.toPath(), StandardCopyOption.REPLACE_EXISTING); }
    }
    private void commit(Table next) throws IOException {
        next.version++;
        saveTable(next);
        Table previous = table;
        table = next;
        notifyTurn(previous);
        scheduleBot(next, BOT_DELAY_MS);
    }
    private void notifyTurn(Table previous) {
        Game old = previous == null ? null : previous.game;
        Game now = table.game;
        int before = old == null ? -1 : old.turn;
        int seat = now == null ? -1 : now.turn;
        if (old instanceof Makao && now instanceof Makao && previous.round == table.round) {
            Makao prior = (Makao)old, current = (Makao)now;
            if (current.lastMoveVersion != prior.lastMoveVersion || current.effectVersion != prior.effectVersion) {
                String effect = current.effectVersion != prior.effectVersion ? current.effect : null;
                turnListener.announce(seat < 0 ? null : table.names.get(seat), current.calls > prior.calls, effect);
            }
        } else if (seat != before || (seat >= 0 && table.round != previous.round)) {
            turnListener.announce(seat < 0 ? null : table.names.get(seat), false, null);
        } else if (seat >= 0 && now instanceof Tysiac && "trick".equals(now.phase)) {
            // The last player to play a card can also lead the next trick.
            if (((Tysiac)now).trick.isEmpty() && (!"trick".equals(old.phase) || !((Tysiac)old).trick.isEmpty()))
                turnListener.announce(table.names.get(seat), false, null);
        }
    }
    private void scheduleBot(Table expected, long delay) {
        if (!open || !expected.botTurn()) return;
        botClock.schedule(() -> {
            try {
                synchronized (this) { if (!open || table != expected) return; }
                // Published tables are immutable. Plan off the request lock and commit only to the same turn.
                Table next = decode(encode(expected));
                next.playBot();
                synchronized (this) { if (open && table == expected) commit(next); }
            } catch (IOException e) {
                System.err.println("Przy Stole: zapis ruchu bota: " + e.getMessage());
                synchronized (this) { if (open && table == expected) scheduleBot(expected, 3500); }
            }
        }, delay, TimeUnit.MILLISECONDS);
    }
    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(); int c;
        while ((c = in.read()) != -1 && c != 10) {
            if (c != 13) bytes.write(c);
            if (bytes.size() > 4096) throw new IOException("header");
        }
        if (c < 0 && bytes.size() == 0) throw new EOFException();
        return new String(bytes.toByteArray(), StandardCharsets.US_ASCII);
    }
    private static String unquote(String s) throws IOException { return URLDecoder.decode(s, "UTF-8"); }
    private static Map<String,String> form(String data) throws IOException {
        Map<String,String> map = new HashMap<>();
        if (data.isEmpty()) return map;
        for (String item : data.split("&")) {
            int split = item.indexOf('=');
            if (split > 0) map.put(unquote(item.substring(0,split)), unquote(item.substring(split+1)));
        }
        return map;
    }
    private static final class Reply {
        final int status; final String type; final byte[] body;
        Reply(int status, String type, byte[] body) { this.status=status; this.type=type; this.body=body; }
    }
    private static Reply json(int status, Map<String,Object> value) {
        return new Reply(status, "application/json; charset=utf-8", new JSONObject(value).toString().getBytes(StandardCharsets.UTF_8));
    }
    private static Reply error(int status, String message) { return json(status, fields("error", message)); }
    private static Reply same() { return new Reply(204, "application/json", new byte[0]); }
    private synchronized Reply api(String path, String method, Map<String,String> h, Map<String,String> p, boolean loopback) throws IOException {
        if (!open) return error(503, "Stół jest zamykany.");
        String token = h.get("x-seat");
        boolean host = loopback && hostKey.equals(h.get("x-table-host"));
        String url = "";
        if (host) {
            String ip = address.ipv4();
            if (ip != null && !ip.isEmpty()) url = "http://" + ip + ":" + port() + "/";
        }
        int seat = table.seat(token);
        if (path.equals("/api/state") && method.equals("GET")) {
            if (String.valueOf(table.version).equals(p.get("v")) && (!host || url.equals(p.get("url")))) return same();
            return json(200, table.view(seat, host, url));
        }
        if (!method.equals("POST") || !"1".equals(h.get("x-table-client"))) return error(403, "Otwórz stronę stołu z kodu QR.");
        String origin = h.get("origin");
        if (origin != null && !origin.equals("http://" + h.get("host"))) return error(403, "Otwórz stronę tego stołu.");
        if (path.equals("/api/host") && !host) return error(403, "Stołem steruje telewizor.");
        if (path.equals("/api/player") && seat < 0) return error(403, "Dołącz ponownie do stołu.");
        if (!(path.equals("/api/join") || path.equals("/api/host") || path.equals("/api/player"))) return error(404, "Brak takiego adresu.");
        String action = p.get("action");
        if (!path.equals("/api/join") && !String.valueOf(table.version).equals(p.get("v"))) {
            // A report identifies the specific missed declaration and can still be valid after another seat moves.
            if (!(path.equals("/api/player") && "reportMakao".equals(action) && table.game instanceof Makao
                    && ((Makao)table.game).reportOpen(seat, p)))
                return error(409, "Sytuacja na stole zmieniła się. Sprawdź aktualny widok.");
        }
        if (path.equals("/api/join") && seat >= 0) return json(200, table.view(seat, false, ""));
        Table next = decode(encode(table));
        if (path.equals("/api/join")) next.join(p.get("name"), p.get("pin"), token);
        else if (action == null) return error(400, "Wybierz ruch.");
        else if (path.equals("/api/host")) next.host(action, p);
        else next.player(seat, action, p);
        commit(next);
        return json(200, table.view(table.seat(token), host, url));
    }
    private void serve(Socket s) {
        try (Socket socket = s) {
            socket.setSoTimeout(3500);
            BufferedInputStream in = new BufferedInputStream(socket.getInputStream());
            String[] first = line(in).split(" ");
            if (first.length != 3 || !(first[0].equals("GET") || first[0].equals("POST"))) return;
            Map<String,String> h = new HashMap<>();
            int total = 0;
            for (String row; !(row=line(in)).isEmpty();) {
                total += row.length(); if (total > 16384) return;
                int at = row.indexOf(':'); if (at <= 0) return;
                h.put(row.substring(0,at).trim().toLowerCase(Locale.ROOT), row.substring(at+1).trim());
            }
            String localHost = socket.getLocalAddress().getHostAddress() + ":" + port();
            Reply r;
            if (!localHost.equals(h.get("host"))) r = error(403, "Użyj adresu IP wyświetlonego na TV.");
            else {
                int q = first[1].indexOf('?');
                String path = q < 0 ? first[1] : first[1].substring(0,q);
                boolean loop = socket.getInetAddress().isLoopbackAddress();
                if (path.startsWith("/api/")) {
                    int length = Integer.parseInt(h.containsKey("content-length") ? h.get("content-length") : "0");
                    if (length < 0 || length > 8192) r = error(400, "Zbyt dużo danych.");
                    else {
                        byte[] body = new byte[length]; new DataInputStream(in).readFully(body);
                        try {
                            String args = first[0].equals("POST") ? new String(body, StandardCharsets.UTF_8) : q < 0 ? "" : first[1].substring(q + 1);
                            r = api(path, first[0], h, form(args), loop);
                        } catch (IllegalArgumentException e) { r = error(400, e.getMessage()); }
                          catch (IOException e) { r = error(503, "Nie udało się zapisać ruchu. Spróbuj ponownie."); }
                    }
                } else if (first[0].equals("GET") && (path.equals("/") || (path.equals("/tv") && loop))) {
                    r = new Reply(200, "text/html; charset=utf-8", assets.get("index.html"));
                } else if (first[0].equals("GET") && path.startsWith("/") && assets.containsKey(path.substring(1)) && !path.equals("/index.html")) {
                    String type = path.endsWith(".js") ? "application/javascript" : path.endsWith(".css") ? "text/css" :
                        path.endsWith(".webp") ? "image/webp" : path.endsWith(".glb") ? "model/gltf-binary" : "font/ttf";
                    r = new Reply(200, type, assets.get(path.substring(1)));
                } else r = error(404, "Brak takiej strony.");
            }
            OutputStream out = socket.getOutputStream();
            String reason = r.status == 200 ? "OK" : r.status == 204 ? "No Content" : "Request Error";
            String headers = "HTTP/1.1 " + r.status + " " + reason + "\r\nContent-Type: " + r.type +
                "\r\nContent-Length: " + r.body.length + "\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff" +
                "\r\nReferrer-Policy: no-referrer\r\nContent-Security-Policy: default-src 'self'; connect-src 'self'; style-src 'self'; script-src 'self'; img-src 'self' data:; frame-ancestors 'none'; base-uri 'none'; form-action 'none'\r\n\r\n";
            out.write(headers.getBytes(StandardCharsets.US_ASCII)); out.write(r.body); out.flush();
        } catch (IOException | RuntimeException ignored) { /* A closed or malformed client cannot change an incomplete request. */ }
    }
}
