package net.kdt.pojavlaunch;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import net.kdt.pojavlaunch.authenticator.microsoft.JavaOwnership;

public class PackTest {
    public static void main(String[] args) throws Exception {
        if (!JavaOwnership.confirmed("{\"items\":[{\"name\":\"game_minecraft\"}]}")
                || JavaOwnership.confirmed("{\"items\":[]}")
                || JavaOwnership.confirmed("{\"items\":[{\"name\":\"game_minecraft_bedrock\"}]}"))
            throw new AssertionError("Java ownership");
        File root = new File(args[0]);
        File fixture = new File(args[1]);
        File manifest = new File(args[2]);
        File fabric = new File(args[3]);
        Map<String,File> files = new HashMap<>();
        files.put(BigMonPack.CHANNEL, manifest);
        JSONArray modules = new JSONObject(Files.readString(manifest.toPath())).getJSONArray("servers")
                .getJSONObject(0).getJSONArray("modules");
        for (int i=1;i<modules.length();i++) {
            JSONObject item = modules.getJSONObject(i).getJSONObject("artifact");
            files.put(item.getString("url"), new File(fixture,item.getString("path")));
        }
        int[] calls = {0};
        BigMonPack pack = new BigMonPack(url -> {
            calls[0]++;
            if (url.endsWith("fabric-profile.json")) return new FileInputStream(fabric);
            return new FileInputStream(files.get(url));
        });
        File versions = new File(root,"versions");
        File current = pack.prepare(root, versions, null, false, s -> {});
        if (calls[0] != 552) throw new AssertionError(calls[0]);
        if (!current.equals(pack.prepare(root,versions,current,false,s -> {})) || calls[0] != 553)
            throw new AssertionError("reinstall");
        File damaged = new File(current,"servers.dat");
        Files.writeString(damaged.toPath(),"damaged");
        if (!current.equals(pack.prepare(root,versions,current,true,s -> {})))
            throw new AssertionError("play overwrote local settings");
        BigMonPack bad = new BigMonPack(url -> url.equals(BigMonPack.CHANNEL) ?
                new FileInputStream(manifest) : new ByteArrayInputStream(new byte[]{1}));
        try {
            bad.prepare(root,versions,current,false,s -> {});
            throw new AssertionError("bad hash accepted");
        } catch(IOException expected) {
            if (!expected.getMessage().contains("inválido")) throw expected;
        }
        File fixed = pack.prepare(root,versions,current,false,s -> {});
        if (fixed.equals(current) || !Files.readString(damaged.toPath()).equals("damaged")
                || calls[0] != 556) throw new AssertionError("repair");
        System.out.println("OK 550 files + Fabric, no-op, corrupt transfer, resume, isolated repair");
    }
}
