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
            if (address.equals(CHANNEL) && !url.toString().equals(CHANNEL))
                throw new IOException("Redirecionamento do canal bloqueado");
            HttpURLConnection conn = (HttpURLConnection)url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            if (address.equals(CHANNEL)) conn.setRequestProperty("Cache-Control", "no-cache");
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

    public static final class Info {
        public final String version, notes;
        public final int mods, files;
        Info(PackChannel pack) {
            version = pack.version;
            notes = pack.notes;
            mods = pack.mods.size();
            files = pack.files.size();
        }
    }

    private PackChannel channel() throws Exception {
        try (InputStream in = source.open(CHANNEL)) { return new PackChannel(in); }
    }

    public Info peek() throws Exception { return new Info(channel()); }
    private Info installed;
    public Info installed() { return installed; }

    private static File child(File root, String path) throws IOException {
        File file = new File(root, path);
        if (!file.getCanonicalFile().equals(new File(root.getCanonicalFile(), path)))
            throw new IOException("Link inesperado no pack");
        return file;
    }

    private static boolean exactMods(File dir, Set<String> expected) throws IOException {
        String[] names = child(dir, "mods").list();
        return names != null && expected.equals(new HashSet<>(Arrays.asList(names)));
    }

    private static JSONObject readJson(File file) throws Exception {
        if (file.length() > 1000000) throw new IOException("Metadados grandes demais");
        return new JSONObject(new String(Files.readAllBytes(file.toPath()), "UTF-8"));
    }

    private static void checkRequired(File dir, PackChannel pack) throws Exception {
        JSONObject marker = readJson(child(dir, PackChannel.MARKER));
        if (!pack.version.equals(marker.getString("version")) || marker.getInt("schema") != 1)
            throw new IOException("A versão informada pelo Addons não coincide com o pack.");
        Set<String> required = new TreeSet<>(Arrays.asList("fabric-api", "fabric-language-kotlin",
                "bigminecraftaddons", "cobblemon", "owo"));
        for (String name : pack.mods) {
            try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(child(dir, "mods/" + name))) {
                java.util.zip.ZipEntry meta = zip.getEntry("fabric.mod.json");
                if (meta == null) continue;
                try (InputStream in = zip.getInputStream(meta)) {
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    transfer(in, bytes, 1000000);
                    String text = bytes.toString("UTF-8").replace("\uFEFF", "");
                    required.remove(new com.google.gson.JsonParser().parse(text).getAsJsonObject().get("id").getAsString());
                }
            }
        }
        if (!required.isEmpty()) throw new IOException("Mods obrigatórios ausentes: " + required);
    }

    private void ensureFabric(File versions, PackChannel pack) throws Exception {
        File json = child(versions, VERSION + "/" + VERSION + ".json");
        if (valid(json, pack.profile)) return;
        File candidate = child(versions, VERSION + "/.candidate-" + pack.revision);
        write(candidate, pack.profile, null);
        JSONObject profile = readJson(candidate);
        if (!VERSION.equals(profile.getString("id")) || !"1.21.1".equals(profile.getString("inheritsFrom"))
                || !"net.fabricmc.loader.impl.launch.knot.KnotClient".equals(profile.getString("mainClass")))
            throw new IOException("Perfil Fabric incompatível");
        JSONArray libraries = profile.getJSONArray("libraries");
        boolean found = false;
        for (int i=0; i<libraries.length(); i++) {
            JSONObject lib = libraries.getJSONObject(i);
            if (!"https://maven.fabricmc.net/".equals(lib.getString("url")))
                throw new IOException("Biblioteca Fabric fora da origem oficial");
            found |= "net.fabricmc:fabric-loader:0.20.1".equals(lib.getString("name"));
        }
        if (!found) throw new IOException("Fabric Loader ausente");
        Files.move(candidate.toPath(), json.toPath(), StandardCopyOption.ATOMIC_MOVE);
    }

    public File prepare(File root, File versions, File current, boolean play, Consumer<String> progress) throws Exception {
        PackChannel pack = channel();
        File result = prepareFiles(root, versions, current, play, progress, pack);
        installed = new Info(pack);
        return result;
    }

    private File prepareFiles(File root, File versions, File current, boolean play, Consumer<String> progress,
                              PackChannel pack) throws Exception {
        Files.createDirectories(root.toPath());
        if (current != null && !root.getCanonicalFile().equals(current.getCanonicalFile().getParentFile()))
            throw new IOException("Perfil fora da pasta BigMonCraft");
        boolean same = current != null && current.isDirectory()
                && current.getName().startsWith(pack.version + "-") && exactMods(current, pack.mods);
        if (same) {
            File marker = child(current, ".bbc-revision");
            same = marker.isFile() && marker.length() == 64
                    && pack.revision.equals(new String(Files.readAllBytes(marker.toPath()), "UTF-8"));
        }
        if (same) {
            for (JSONObject item : pack.files) {
                String path = item.getString("path");
                boolean mutable = play && (path.equals("servers.dat") ||
                        (path.startsWith("config/") && !path.equals(PackChannel.MARKER)));
                File file = child(current, path);
                if (!file.isFile() || (!mutable && !valid(file, item))) { same = false; break; }
            }
            if (same) {
                ensureFabric(versions, pack);
                return current;
            }
        }
        File stage = child(root, ".staging-" + pack.revision);
        long needed = pack.bytes;
        for (JSONObject item : pack.files) {
            if (valid(child(stage, item.getString("path")), item)) needed -= item.getLong("size");
        }
        if (root.getUsableSpace() < needed + 67108864L)
            throw new IOException("Espaço livre necessário: " + (needed/1048576 + 65) + " MiB");
        int i = 0;
        for (JSONObject item : pack.files) {
            String path = item.getString("path");
            if (++i % 5 == 0 || i == 1 || i == pack.files.size())
                progress.accept("Pack " + pack.version + " • " + i + "/" + pack.files.size());
            write(child(stage, path), item, current == null ? null : child(current, path));
        }
        if (!exactMods(stage, pack.mods)) throw new IOException("Mods extras na preparação");
        checkRequired(stage, pack);
        File localOptions = current == null ? null : child(current, "options.txt");
        Path target = child(stage, "options.txt").toPath();
        if (localOptions != null && localOptions.isFile() && localOptions.length() <= 1000000) {
            Files.copy(localOptions.toPath(), target, StandardCopyOption.REPLACE_EXISTING);
        } else {
            Path template = child(stage, "config/defaultoptions/options.txt").toPath();
            String options = new String(Files.readAllBytes(template), "UTF-8")
                    .replace("renderDistance:20", "renderDistance:5")
                    .replace("simulationDistance:25", "simulationDistance:5")
                    .replace("maxFps:120", "maxFps:30")
                    .replace("lang:en_us", "lang:pt_br");
            Files.write(target, options.getBytes("UTF-8"));
        }
        Files.write(child(stage, ".bbc-revision").toPath(), pack.revision.getBytes("UTF-8"));
        ensureFabric(versions, pack);
        File ready = child(root, pack.version + "-" + UUID.randomUUID());
        Files.move(stage.toPath(), ready.toPath(), StandardCopyOption.ATOMIC_MOVE);
        return ready;
    }
}
