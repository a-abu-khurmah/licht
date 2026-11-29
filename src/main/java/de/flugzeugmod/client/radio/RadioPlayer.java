package de.flugzeugmod.client.radio;

import de.flugzeugmod.FlugzeugMod;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Spielt einen Internet-Radiostream (MP3) ab.
 * <p>
 * Läuft in einem eigenen Hintergrund-Thread: Verbindung aufbauen (auch "ICY"-Server),
 * MP3 mit JLayer dekodieren und über Java-Sound ausgeben. Der aktuelle Titel kommt aus
 * den ICY-Metadaten des Senders ("StreamTitle").
 */
public final class RadioPlayer {
    public enum State { OFF, CONNECTING, PLAYING, ERROR }

    private static volatile int generation;
    private static volatile Socket socket;
    private static volatile RadioStations.Station current;
    private static volatile String nowPlaying = "";
    private static volatile State state = State.OFF;

    /** Lautstärke des Radios (0..1, im Radio-Menü einstellbar). */
    public static volatile float volume = 0.7f;
    /** Minecraft-Gesamtlautstärke, wird jeden Tick vom Client gesetzt. */
    public static volatile float masterVolume = 1f;

    private RadioPlayer() {
    }

    public static RadioStations.Station current() {
        return current;
    }

    public static String nowPlaying() {
        return nowPlaying;
    }

    public static State state() {
        return state;
    }

    public static synchronized void play(RadioStations.Station station) {
        stop();
        int gen = ++generation;
        current = station;
        nowPlaying = "";
        state = State.CONNECTING;
        Thread thread = new Thread(() -> run(station, gen), "FlugzeugMod-Radio");
        thread.setDaemon(true);
        thread.start();
    }

    public static synchronized void stop() {
        generation++;
        current = null;
        nowPlaying = "";
        state = State.OFF;
        Socket s = socket;
        socket = null;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static boolean active(int gen) {
        return generation == gen;
    }

    private static void run(RadioStations.Station station, int gen) {
        SourceDataLine line = null;
        try {
            Connection conn = open(resolvePlaylist(station.url()), 5);
            if (!active(gen)) {
                conn.socket.close();
                return;
            }
            socket = conn.socket;
            InputStream in = conn.metaInt > 0
                    ? new IcyInputStream(conn.in, conn.metaInt, title -> { if (active(gen)) nowPlaying = title; })
                    : conn.in;
            Bitstream bitstream = new Bitstream(new BufferedInputStream(in, 64 * 1024));
            Decoder decoder = new Decoder();
            byte[] bytes = new byte[0];

            while (active(gen)) {
                Header header = bitstream.readFrame();
                if (header == null) break; // Stream zu Ende
                SampleBuffer out = (SampleBuffer) decoder.decodeFrame(header, bitstream);
                if (line == null) {
                    AudioFormat format = new AudioFormat(decoder.getOutputFrequency(), 16,
                            decoder.getOutputChannels(), true, false);
                    line = AudioSystem.getSourceDataLine(format);
                    line.open(format, decoder.getOutputFrequency() * decoder.getOutputChannels()); // ~0,5 s Puffer
                    line.start();
                    state = State.PLAYING;
                }
                short[] samples = out.getBuffer();
                int len = out.getBufferLength();
                if (bytes.length < len * 2) bytes = new byte[len * 2];
                float gain = volume * masterVolume;
                for (int i = 0; i < len; i++) {
                    int v = Math.max(-32768, Math.min(32767, Math.round(samples[i] * gain)));
                    bytes[i * 2] = (byte) v;
                    bytes[i * 2 + 1] = (byte) (v >> 8);
                }
                line.write(bytes, 0, len * 2);
                bitstream.closeFrame();
            }
            if (active(gen)) state = State.ERROR; // Stream unerwartet beendet
        } catch (Exception e) {
            if (active(gen)) {
                state = State.ERROR;
                FlugzeugMod.LOGGER.warn("Radio: {} konnte nicht abgespielt werden: {}", station.name(), e.toString());
            }
        } finally {
            if (line != null) {
                line.stop();
                line.close();
            }
        }
    }

    // ------------------------------------------------------------------
    //  Verbindung (eigener kleiner HTTP-Client, weil viele Radioserver mit
    //  "ICY 200 OK" antworten, was Javas HTTP-Klassen nicht akzeptieren)
    // ------------------------------------------------------------------

    private record Connection(Socket socket, InputStream in, int metaInt) {
    }

    private static Connection open(String url, int redirectsLeft) throws IOException {
        URI uri = URI.create(url.trim());
        boolean https = "https".equalsIgnoreCase(uri.getScheme());
        String host = uri.getHost();
        int port = uri.getPort() > 0 ? uri.getPort() : (https ? 443 : 80);
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();

        Socket raw = new Socket();
        raw.connect(new InetSocketAddress(host, port), 8000);
        raw.setSoTimeout(15000);
        Socket s = raw;
        if (https) {
            SSLSocket ssl = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(raw, host, port, true);
            ssl.startHandshake();
            s = ssl;
        }
        OutputStream out = s.getOutputStream();
        String request = "GET " + path + " HTTP/1.0\r\n"
                + "Host: " + host + (uri.getPort() > 0 ? ":" + port : "") + "\r\n"
                + "User-Agent: FlugzeugMod/1.0 (Minecraft Fabric)\r\n"
                + "Accept: */*\r\n"
                + "Icy-MetaData: 1\r\n"
                + "Connection: close\r\n\r\n";
        out.write(request.getBytes(StandardCharsets.US_ASCII));
        out.flush();

        InputStream in = new BufferedInputStream(s.getInputStream(), 16 * 1024);
        String status = readLine(in);
        Map<String, String> headers = new HashMap<>();
        String headerLine;
        while (!(headerLine = readLine(in)).isEmpty()) {
            int c = headerLine.indexOf(':');
            if (c > 0) headers.put(headerLine.substring(0, c).trim().toLowerCase(Locale.ROOT), headerLine.substring(c + 1).trim());
        }
        String[] parts = status.split(" ");
        int code = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 0;
        if (code >= 300 && code < 400 && headers.containsKey("location") && redirectsLeft > 0) {
            s.close();
            return open(uri.resolve(headers.get("location")).toString(), redirectsLeft - 1);
        }
        if (code != 200) {
            s.close();
            throw new IOException("Server antwortet mit " + status);
        }
        int metaInt = 0;
        try {
            metaInt = Integer.parseInt(headers.getOrDefault("icy-metaint", "0"));
        } catch (NumberFormatException ignored) {
        }
        return new Connection(s, in, metaInt);
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') buf.write(b);
            if (buf.size() > 8192) throw new IOException("Kopfzeile zu lang");
        }
        return buf.toString(StandardCharsets.ISO_8859_1);
    }

    /** .pls- und .m3u-Wiedergabelisten: erste Stream-Adresse darin verwenden. */
    private static String resolvePlaylist(String url) throws IOException {
        String lower = url.toLowerCase(Locale.ROOT);
        if (!(lower.endsWith(".pls") || lower.endsWith(".m3u"))) return url;
        Connection conn = open(url, 5);
        String text;
        try (InputStream in = conn.in) {
            text = new String(in.readNBytes(64 * 1024), StandardCharsets.UTF_8);
        } finally {
            conn.socket.close();
        }
        for (String line : text.split("\\r?\\n")) {
            String l = line.trim();
            if (l.toLowerCase(Locale.ROOT).startsWith("file") && l.contains("=")) l = l.substring(l.indexOf('=') + 1).trim();
            if (l.startsWith("http://") || l.startsWith("https://")) return l;
        }
        throw new IOException("Keine Stream-Adresse in der Wiedergabeliste");
    }

    /** Entfernt die ICY-Metadaten aus dem Audiostrom und liest dabei den aktuellen Titel. */
    private static final class IcyInputStream extends InputStream {
        private final InputStream in;
        private final int metaInt;
        private final java.util.function.Consumer<String> onTitle;
        private int untilMeta;

        IcyInputStream(InputStream in, int metaInt, java.util.function.Consumer<String> onTitle) {
            this.in = in;
            this.metaInt = metaInt;
            this.onTitle = onTitle;
            this.untilMeta = metaInt;
        }

        private void readMeta() throws IOException {
            int len = in.read();
            if (len < 0) return;
            if (len > 0) {
                byte[] meta = in.readNBytes(len * 16);
                String s = new String(meta, StandardCharsets.UTF_8);
                int start = s.indexOf("StreamTitle='");
                if (start >= 0) {
                    int end = s.indexOf("';", start + 13);
                    String title = end > start ? s.substring(start + 13, end) : s.substring(start + 13);
                    onTitle.accept(title.trim());
                }
            }
            untilMeta = metaInt;
        }

        @Override
        public int read() throws IOException {
            if (untilMeta == 0) readMeta();
            int b = in.read();
            if (b >= 0) untilMeta--;
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (untilMeta == 0) readMeta();
            int n = in.read(b, off, Math.min(len, untilMeta));
            if (n > 0) untilMeta -= n;
            return n;
        }

        @Override
        public void close() throws IOException {
            in.close();
        }
    }
}
