package net.kdt.pojavlaunch.fragments;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import com.kdt.mcgui.mcVersionSpinner;
import net.kdt.pojavlaunch.BigMonPack;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.value.launcherprofiles.*;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicBoolean;

final class BigMonMenu {
    private static final String KEY = "62b5c771-8dde-4762-a52f-d761394bbe06";
    private static final String PREVIOUS = "576ab4c3-bdf7-4589-9ad3-f3fd547ea6fa";
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    private final Activity activity;
    private final mcVersionSpinner spinner;
    private final Button play;
    private final Button install;
    private final TextView status;
    private BigMonPack.Info info;
    private boolean started;

    BigMonMenu(Activity host, mcVersionSpinner versions, Button play, Button install, Button notes, Button repair, TextView status) {
        activity = host;
        spinner = versions;
        this.play = play;
        this.install = install;
        this.status = status;
        labels();
        notes.setText("Notas do pack");
        notes.setOnClickListener(v -> {
            String summary = info == null ? status.getText().toString() :
                    "Versão " + info.version + " • " + info.mods + " mods • " + info.files + " arquivos\n\n" +
                    (info.notes.isEmpty() ? "Sem notas para esta versão." : info.notes);
            dialog("BigMonCraft • Além das Ruínas", summary +
                    "\n\nFabric 1.21.1 • Java 21\nToque: Lançar, Equipe e setas.\n\n" +
                    "Base Amethyst 1.1.7 / PojavLauncher • LGPLv3\n" +
                    "github.com/AngelAuraMC/Amethyst-Android");
        });
        new Thread(() -> {
            try {
                BigMonPack.Info channel = new BigMonPack().peek();
                activity.runOnUiThread(() -> {
                    if (!started && status.isAttachedToWindow()) showInfo(channel);
                });
            } catch (Exception failure) {
                activity.runOnUiThread(() -> {
                    if (!started) status.setText("Canal indisponível • Toque em Jogar para tentar de novo");
                });
            }
        }, "BigMonChannel").start();
        repair.setText("Reparar arquivos");
        repair.setOnClickListener(v -> {
            MinecraftProfile previous = LauncherProfiles.mainProfileJson.profiles.get(PREVIOUS);
            AlertDialog.Builder options = new AlertDialog.Builder(activity).setTitle("Reparar BigMonCraft")
                    .setMessage("Conferir todos os arquivos com a versão atual do servidor e restaurar os padrões em caso de divergência? O perfil anterior continuará no aparelho.")
                    .setPositiveButton("Reparar", (d,w) -> prepare(false))
                    .setNegativeButton("Cancelar", null);
            if (previous != null) options.setNeutralButton("Usar anterior como base", (d,w) -> prepare(false, previous));
            options.show();
        });
        install.setOnClickListener(v -> prepare(false));
        play.setOnClickListener(v -> prepare(true));
    }

    private MinecraftProfile current() {
        return LauncherProfiles.mainProfileJson.profiles.get(KEY);
    }

    private void showInfo(BigMonPack.Info value) {
        info = value;
        status.setText("Java 1.21.1   •   Pack " + value.version + "   •   " + value.mods + " mods");
    }

    private void labels() {
        play.setText("Jogar BigMonCraft");
        install.setText(current() == null ? "Instalar" : "Atualizar");
    }

    private void dialog(String title, String message) {
        new AlertDialog.Builder(activity).setTitle(title).setMessage(message)
                .setPositiveButton("Entendi", null).show();
    }

    private void prepare(boolean launch) {
        prepare(launch, current());
    }

    private void prepare(boolean launch, MinecraftProfile old) {
        if (Tools.isLocalProfile(activity) || Tools.isDemoProfile(activity) || !Tools.hasOnlineProfile()) {
            dialog("Conta necessária", "Selecione uma conta Microsoft com Minecraft Java Edition.");
            return;
        }
        if (!Tools.isOnline(activity)) {
            dialog("Sem conexão", "Conecte-se para verificar a versão do pack.");
            return;
        }
        if (!BUSY.compareAndSet(false,true)) return;
        started = true;
        File root = new File(Tools.DIR_GAME_HOME,"bigmoncraft");
        File active = old == null || old.gameDir == null ? null : Tools.getGameDirPath(old);
        play.setText("Conferindo arquivos…");
        new Thread(() -> {
            try {
                BigMonPack installer = new BigMonPack();
                File ready = installer.prepare(root, new File(Tools.DIR_HOME_VERSION),active,launch,
                        text -> activity.runOnUiThread(() -> play.setText(text)));
                File controls = new File(Tools.CTRLMAP_PATH, "BigMonCraft.json");
                Files.createDirectories(controls.getParentFile().toPath());
                if (!controls.exists()) {
                    try (InputStream in = activity.getAssets().open("bigmon-touch.json")) {
                        File temp = File.createTempFile("bbc", ".part", controls.getParentFile());
                        Files.copy(in,temp.toPath(),StandardCopyOption.REPLACE_EXISTING);
                        Files.move(temp.toPath(), controls.toPath(), StandardCopyOption.ATOMIC_MOVE);
                    }
                }
                activity.runOnUiThread(() -> {
                    showInfo(installer.installed());
                    finish(ready,launch,null);
                });
            } catch (Exception error) {
                activity.runOnUiThread(() -> finish(null,false,error));
            }
        }, "BigMonPack").start();
    }

    private void finish(File ready, boolean launch, Exception error) {
        BUSY.set(false);
        if (activity.isFinishing() || activity.isDestroyed() || !play.isAttachedToWindow()) return;
        try {
            if (error != null) throw error;
            MinecraftProfile profile = current() == null ? new MinecraftProfile() : new MinecraftProfile(current());
            profile.name = "BigMonCraft " + info.version;
            profile.lastVersionId = BigMonPack.VERSION;
            profile.gameDir = Tools.LAUNCHERPROFILES_RTPREFIX + "bigmoncraft/" + ready.getName();
            profile.controlFile = "BigMonCraft.json";
            LauncherProfiles.load();
            MinecraftLauncherProfiles profiles = LauncherProfiles.mainProfileJson;
            MinecraftProfile old = current();
            if (old != null && !profile.gameDir.equals(old.gameDir)) {
                old.name = "BigMonCraft • anterior";
                profiles.profiles.put(PREVIOUS, old);
            }
            profiles.profiles.put(KEY,profile);
            Path path = Paths.get(Tools.GAME_PROFILES_FILE);
            Path temp = Files.createTempFile(path.getParent(), "bbc", ".part");
            Files.write(temp, profiles.toJson().getBytes("UTF-8"));
            Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE);
            spinner.reloadProfiles();
            spinner.setProfileSelection(spinner.getProfileAdapter().resolveProfileIndex(KEY));
            if (launch) {
                new AlertDialog.Builder(activity).setTitle("Compatibilidade gráfica")
                    .setMessage("O Amethyst não oferece suporte oficial ao Sodium. Pode haver falhas gráficas ou encerramento do jogo. Testar com o pack completo?")
                    .setNegativeButton("Cancelar",null)
                    .setPositiveButton("Testar", (d,w) -> ExtraCore.setValue(ExtraConstants.LAUNCH_GAME,true)).show();
            } else Toast.makeText(activity,"Pack verificado",Toast.LENGTH_SHORT).show();
        } catch (Exception failure) {
            LauncherProfiles.load();
            status.setText("Não foi possível confirmar a versão do pack");
            dialog("Falha ao preparar o jogo",failure.getMessage() + "\nTente Reparar arquivos.");
        } finally {
            labels();
        }
    }
}
