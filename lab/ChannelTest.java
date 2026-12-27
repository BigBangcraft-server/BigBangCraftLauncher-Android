package net.kdt.pojavlaunch;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

public class ChannelTest {
    static void rejects(JSONObject manifest) throws Exception {
        try {
            new PackChannel(new ByteArrayInputStream(manifest.toString().getBytes("UTF-8")));
            throw new AssertionError("Invalid manifest accepted");
        } catch (IOException expected) {
            if (!expected.getMessage().startsWith("Manifesto")) throw expected;
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        Path previous = Paths.get(args[1]);
        String raw = Files.readString(previous.resolve("launcher/distribution.json"));
        JSONObject manifest = new JSONObject(raw);
        JSONObject server = manifest.getJSONArray("servers").getJSONObject(0);
        JSONObject module = server.getJSONArray("modules").getJSONObject(1);
        JSONObject item = module.getJSONObject("artifact");
        String path = item.getString("path");
        String url = item.getString("url");
        for (String invalid : Arrays.asList("mods/../other.jar", "config//x", "/outside", "config/a\\b", "config/./x")) {
            module.put("id", invalid);
            item.put("path", invalid);
            rejects(manifest);
        }
        module.put("id", path);
        item.put("path", path);
        for (String invalid : Arrays.asList(url.replace("https:", "http:"), url.replace(".br/", ".br.invalid/"),
                url.replace("1.0.14-", "1.0.99-"))) {
            item.put("url", invalid);
            rejects(manifest);
        }
        item.put("url", url);
        String hash = item.getString("sha256");
        item.put("sha256", "abcd");
        rejects(manifest);
        item.put("sha256", hash);
        server.put("id", "wrong");
        rejects(manifest);
        server.put("id", "bigmoncraft");
        server.getJSONArray("modules").put(module);
        rejects(manifest);
        System.out.println("OK invalid paths, duplicate, origins, mixed releases, hash and server");
        Map<String,String> paths = new HashMap<>();
        PackChannel old = new PackChannel(new ByteArrayInputStream(raw.getBytes("UTF-8")));
        for (JSONObject file : old.files) paths.put(file.getString("url"), file.getString("path"));
        File versions = root.resolve("versions").toFile();
        File active;
        try (ZipFile archive = new ZipFile(previous.resolve("BigMonCraft-1.0.14-Technic.zip").toFile())) {
            BigMonPack first = new BigMonPack(address -> {
                if (address.equals(BigMonPack.CHANNEL)) return new ByteArrayInputStream(raw.getBytes("UTF-8"));
                if (address.endsWith("/fabric-profile.json"))
                    return Files.newInputStream(previous.resolve("launcher/fabric-profile.json"));
                return archive.getInputStream(archive.getEntry(paths.get(address)));
            });
            active = first.prepare(root.toFile(), versions, null, false, s -> {});
            if (!first.installed().version.equals("1.0.14")) throw new AssertionError("old version");
        }
        Files.writeString(active.toPath().resolve("options.txt"), "lang:pt_br\nrenderDistance:6");
        List<String> downloads = new ArrayList<>();
        BigMonPack live = new BigMonPack(address -> {
            if (!address.equals(BigMonPack.CHANNEL)) downloads.add(address);
            return BigMonPack.download(address);
        });
        File upgraded = live.prepare(root.toFile(), versions, active, true, s -> {});
        BigMonPack.Info info = live.installed();
        System.out.println("1.0.14 -> " + info.version + " • " + info.mods + " mods • " + downloads);
        if (!"1.0.15".equals(info.version) || downloads.size() != 3 || !info.notes.contains("1.0.15")
                || !Files.readString(upgraded.toPath().resolve("options.txt")).contains("renderDistance:6")
                || !new File(active,"mods/big-minecraft-addons-0.8.17+porto.5-client.jar").exists()
                || new File(upgraded,"mods/big-minecraft-addons-0.8.17+porto.5-client.jar").exists())
            throw new AssertionError("unexpected channel or upgrade");
        if (!upgraded.equals(live.prepare(root.toFile(), versions, upgraded, true, s -> {})) || downloads.size() != 3)
            throw new AssertionError("duplicate transfer");
        System.out.println("OK live delta, old folder, removed mod, settings, notes, no-op");
    }
}
