package net.kdt.pojavlaunch;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Consumer;

public final class BigMonPack {
    public static final String VERSION = "fabric-loader-0.20.1-1.21.1";
    static final String CHANNEL = "https://bigbangcraft.com.br/launcher/pack/distribution.json";
    static final String PIN = "5c5b6d6649edfa657341dd04d73101e76fcd7e921068c80fac908ff3cd21923f";
    static final List<String> HOSTS = Arrays.asList("bigbangcraft.com.br", "cdn.modrinth.com",
            "edge.forgecdn.net", "mediafilez.forgecdn.net", "media.forgecdn.net", "maven.fabricmc.net");

    interface Source { InputStream open(String url) throws IOException; }
    private final Source source;
    public BigMonPack() { this(BigMonPack::download); }
    BigMonPack(Source source) { this.source = source; }

    static InputStream download(String address) throws IOException {
        URL url = new URL(address);
        for (int hop = 0; hop < 5; hop++) {
            if (!"https".equals(url.getProtocol()) || !HOSTS.contains(url.getAuthority()))
                throw new IOException("Origem não autorizada");
            HttpURLConnection conn = (HttpURLConnection)url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(45000);
            conn.setRequestProperty("User-Agent", "BigBangCraftLauncher/2.2.5");
            int status = conn.getResponseCode();
            if (status == 200) return conn.getInputStream();
            String next = conn.getHeaderField("Location");
            conn.disconnect();
            if (status < 300 || status >= 400 || next == null)
                throw new IOException("HTTP " + status + " em " + url.getHost());
            url = new URL(url, next);
        }
        throw new IOException("Redirecionamentos excessivos");
    }

    static String transfer(InputStream input, OutputStream out, long limit) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[65536];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if ((limit -= count) < 0) throw new IOException("Tamanho excedido");
            digest.update(buffer, 0, count);
            if (out != null) out.write(buffer, 0, count);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) hex.append(Integer.toHexString((b & 255) + 256).substring(1));
        return hex.toString();
    }

    static boolean valid(File file, JSONObject item) throws Exception {
        if (!file.isFile() || file.length() != item.getLong("size")) return false;
        try (InputStream in = new FileInputStream(file)) {
            return transfer(in, null, file.length()).equals(item.getString("sha256"));
        }
    }

    void write(File file, JSONObject item, File from) throws Exception {
        if (valid(file, item)) return;
        Files.createDirectories(file.getParentFile().toPath());
        File temp = File.createTempFile("bbc", ".part", file.getParentFile());
        try {
            try (InputStream in = from != null && valid(from, item) ?
                    new FileInputStream(from) : source.open(item.getString("url"));
                 FileOutputStream out = new FileOutputStream(temp)) {
                String hash = transfer(in, out, item.getLong("size"));
                if (!hash.equals(item.getString("sha256")) || temp.length() != item.getLong("size"))
                    throw new IOException("Arquivo inválido: " + file.getName());
                out.getFD().sync();
            }
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE);
        } finally {
            temp.delete();
        }
    }

    // Only a reviewed manifest may provide filesystem paths and executable downloads.
    public File prepare(File root, File versions, File current, boolean play, Consumer<String> progress) throws Exception {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (InputStream in = source.open(CHANNEL)) {
            if (!PIN.equals(transfer(in, data, 4000000)))
                throw new IOException("Canal mudou. Aguardando revisão do novo manifesto.");
        }
        JSONObject server = new JSONObject(data.toString("UTF-8")).getJSONArray("servers").getJSONObject(0);
        JSONArray modules = server.getJSONArray("modules");
        JSONArray children = modules.getJSONObject(0).getJSONArray("subModules");
        JSONObject profile = children.getJSONObject(children.length()-1);
        if (!VERSION.equals(profile.getString("id"))) throw new IOException("Fabric incompatível");
        File json = new File(versions, VERSION + "/" + VERSION + ".json");
        write(json, profile.getJSONObject("artifact"), null);
        boolean same = current != null && current.isDirectory();
        Set<String> mods = new HashSet<>();
        for (int i = 1; i < modules.length(); i++) {
            JSONObject item = modules.getJSONObject(i).getJSONObject("artifact");
            String path = item.getString("path");
            if (path.startsWith("mods/")) mods.add(path.substring(5));
            // Runtime settings may change after the first start. Repair checks every byte.
            boolean mutable = play && (path.equals("servers.dat") || (path.startsWith("config/")
                    && !path.equals("config/bigminecraftaddons/modpack.json")));
            if (same) {
                File existing = new File(current, path);
                if (!existing.isFile() || (!mutable && !valid(existing, item))) same = false;
            }
        }
        if (same && mods.equals(new HashSet<>(Arrays.asList(new File(current, "mods").list()))))
            return current;
        Files.createDirectories(root.toPath());
        if (root.getUsableSpace() < 600000000L) throw new IOException("Libere 600 MB para preparar o pack.");
        // Keep resumable downloads separate from the active and previous profiles.
        File stage = new File(root, ".staging-" + PIN.substring(0,12));
        for (int i = 1; i < modules.length(); i++) {
            JSONObject item = modules.getJSONObject(i).getJSONObject("artifact");
            String path = item.getString("path");
            if (i % 5 == 0 || i == 1) progress.accept("Preparando " + i + " de " + (modules.length()-1));
            write(new File(stage, path), item, current == null ? null : new File(current, path));
        }
        if (!mods.equals(new HashSet<>(Arrays.asList(new File(stage, "mods").list()))))
            throw new IOException("Mods extras na preparação");
        // Keep the verified Default Options template intact. Seed mobile settings separately.
        Path template = new File(stage, "config/defaultoptions/options.txt").toPath();
        String options = new String(Files.readAllBytes(template), "UTF-8")
                .replace("renderDistance:20", "renderDistance:5")
                .replace("simulationDistance:25", "simulationDistance:5")
                .replace("maxFps:120", "maxFps:30")
                .replace("lang:en_us", "lang:pt_br");
        Files.write(new File(stage, "options.txt").toPath(), options.getBytes("UTF-8"));
        File ready = new File(root, server.getString("version") + "-" + UUID.randomUUID());
        Files.move(stage.toPath(), ready.toPath(), StandardCopyOption.ATOMIC_MOVE);
        return ready;
    }
}
