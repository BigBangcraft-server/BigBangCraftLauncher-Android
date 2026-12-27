package net.kdt.pojavlaunch;

import org.json.*;
import java.io.*;
import java.net.URI;
import java.util.*;
import java.util.regex.Pattern;

/** Mirrors the website exporter. Only the fixed HTTPS channel may describe an installation. */
final class PackChannel {
    private static final String BASE = "https://bigbangcraft.com.br/launcher/pack/releases/";
    private static final Set<String> ROOTS = new HashSet<>(Arrays.asList("mods", "resourcepacks",
            "datapacks", "shaderpacks", "config", "defaultconfigs", "scripts", "fancymenu_data",
            "moonlight-global-datapacks", "licenses"));
    static final String MARKER = "config/bigminecraftaddons/modpack.json";
    final String version, notes, revision, prefix;
    final List<JSONObject> files = new ArrayList<>();
    final Set<String> mods = new HashSet<>();
    final JSONObject profile;
    long bytes;

    private static void require(boolean ok, String problem) throws IOException {
        if (!ok) throw new IOException("Manifesto incompatível: " + problem);
    }

    PackChannel(InputStream stream) throws Exception {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        revision = BigMonPack.transfer(stream, raw, 4000000);
        JSONObject manifest = new JSONObject(raw.toString("UTF-8"));
        JSONArray servers = manifest.getJSONArray("servers");
        require("1.0.0".equals(manifest.getString("version")) && servers.length() == 1, "formato");
        JSONObject server = servers.getJSONObject(0);
        require("bigmoncraft".equals(server.getString("id"))
                && "play.bigbangcraft.com.br".equals(server.getString("address")), "servidor");
        require("1.21.1".equals(server.getString("minecraftVersion"))
                && server.getJSONObject("javaOptions").getInt("suggestedMajor") == 21, "Minecraft ou Java");
        version = server.getString("version");
        require(version.matches("[0-9]+[.][0-9]+[.][0-9]+(-[a-zA-Z0-9_.-]+)?") && version.length() <= 64, "versão");
        String icon = server.getString("icon");
        require(icon.matches(Pattern.quote(BASE + version) + "-[a-f0-9]{12}/logo[.]png"), "release");
        prefix = icon.substring(0, icon.length() - "logo.png".length());
        notes = readNotes(server.opt("notes"));
        JSONArray modules = server.getJSONArray("modules");
        require(modules.length() > 1 && modules.length() <= 5000, "quantidade de arquivos");
        JSONObject loader = modules.getJSONObject(0);
        require("Fabric".equals(loader.getString("type"))
                && "net.fabricmc:fabric-loader:0.20.1".equals(loader.getString("id")), "Fabric Loader");
        JSONArray children = loader.getJSONArray("subModules");
        JSONObject fabric = children.getJSONObject(children.length()-1);
        require("VersionManifest".equals(fabric.getString("type"))
                && BigMonPack.VERSION.equals(fabric.getString("id")), "perfil Fabric");
        profile = fabric.getJSONObject("artifact");
        checkHash(profile);
        require(profile.getLong("size") <= 1000000
                && (prefix + "fabric-profile.json").equals(profile.getString("url")), "origem Fabric");
        Set<String> paths = new HashSet<>();
        for (int i=1; i<modules.length(); i++) {
            JSONObject module = modules.getJSONObject(i);
            JSONObject item = module.getJSONObject("artifact");
            String path = item.getString("path");
            require("File".equals(module.getString("type")) && path.equals(module.getString("id")), "tipo de arquivo");
            checkPath(path);
            require(paths.add(path.toLowerCase(Locale.ROOT)), "destino repetido");
            checkHash(item);
            checkOrigin(path, item.getString("url"));
            bytes += item.getLong("size");
            require(bytes <= 4L*1024*1024*1024, "tamanho do pack");
            files.add(item);
            if (path.startsWith("mods/")) {
                require(path.matches("mods/[^/]+[.]jar"), "mod fora da pasta");
                mods.add(path.substring(5));
            }
        }
        require(!mods.isEmpty() && paths.contains(MARKER) && paths.contains("servers.dat")
                && paths.contains("config/defaultoptions/options.txt"), "pack incompleto");
    }

    private String readNotes(Object value) {
        if (value instanceof String) return (String)value;
        if (value instanceof JSONArray) {
            JSONArray history = (JSONArray)value;
            for (int i=0; i<history.length(); i++) {
                JSONObject note = history.optJSONObject(i);
                if (note != null && version.equals(note.optString("version"))) return note.optString("content");
            }
        }
        return "";
    }

    static void checkPath(String path) throws IOException {
        String[] parts = path.split("/", -1);
        require(path.length() <= 512 && (path.equals("servers.dat") ||
                (parts.length > 1 && ROOTS.contains(parts[0]))), "pasta de destino");
        for (String part : parts) {
            require(!part.isEmpty() && !part.equals(".") && !part.equals("..")
                    && !part.contains("\\") && !part.contains(":") && !part.contains("%")
                    && part.chars().noneMatch(Character::isISOControl), "caminho de arquivo");
        }
    }

    private static void checkHash(JSONObject item) throws Exception {
        require(item.getString("sha256").matches("[a-f0-9]{64}") && item.getLong("size") >= 0
                && item.getLong("size") <= 1073741824L, "SHA-256 ou tamanho");
    }

    private void checkOrigin(String path, String address) throws Exception {
        URI uri = new URI(address);
        require("https".equals(uri.getScheme()) && uri.getRawQuery() == null && uri.getRawFragment() == null
                && uri.normalize().equals(uri) && !uri.getPath().contains(".."), "URL");
        if ("cdn.modrinth.com".equals(uri.getRawAuthority()) && uri.getPath().startsWith("/data/")) return;
        if ("edge.forgecdn.net".equals(uri.getRawAuthority()) && uri.getPath().startsWith("/files/")) return;
        require(address.matches(Pattern.quote(prefix) + "files/[0-9]+"), "origem ou release");
        require(!path.matches("(resourcepacks|datapacks|shaderpacks)/.*")
                && (!path.startsWith("mods/") || path.startsWith("mods/big-minecraft-addons-")), "redistribuição");
    }
}
