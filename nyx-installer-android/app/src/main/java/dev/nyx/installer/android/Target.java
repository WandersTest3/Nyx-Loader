package dev.nyx.installer.android;

import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Environment;
import android.provider.DocumentsContract;
import dev.nyx.installer.R;
import java.util.ArrayList;
import java.util.List;

enum Target {
    FCL_SHARED("com.tungsten.fcl", R.string.fcl_shared, Family.FCL),
    FCL_PRIVATE("com.tungsten.fcl", R.string.fcl_private, Family.FCL),
    ZALITH2("com.movtery.zalithlauncher.v2", R.string.zalith2, Family.ZALITH),
    ZALITH("com.movtery.zalithlauncher", R.string.zalith, Family.ZALITH),
    POJAV("net.kdt.pojavlaunch", R.string.pojav, Family.PROFILES),
    AMETHYST("org.angelauramc.amethyst", R.string.amethyst, Family.PROFILES),
    OTHER(null, R.string.other, Family.PLAIN),
    JSON(null, R.string.json, Family.PLAIN);

    enum Family {
        FCL, ZALITH, PROFILES, PLAIN
    }

    static final String STORAGE = "com.android.externalstorage.documents";

    final String packageName;
    final int name;
    final Family family;

    Target(String packageName, int name, Family family) {
        this.packageName = packageName;
        this.name = name;
        this.family = family;
    }

    static List<Target> available(Context context) {
        List<Target> result = new ArrayList<>();
        for (Target target : values()) {
            if (target.packageName == null || installed(context, target.packageName)) {
                result.add(target);
            }
        }
        return result;
    }

    private static boolean installed(Context context, String packageName) {
        try {
            context.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException missing) {
            return false;
        }
    }

    String authority() {
        switch (this) {
            case FCL_SHARED:
                return STORAGE;
            case FCL_PRIVATE:
            case ZALITH2:
                return packageName + ".document.provider";
            case ZALITH:
                return packageName + ".storage_provider";
            case POJAV:
            case AMETHYST:
                return packageName + ".scoped.gamefolder";
            default:
                return null;
        }
    }

    boolean opensDirectly() {
        return this != FCL_PRIVATE && this != ZALITH2;
    }

    Uri startFolder() {
        switch (this) {
            case FCL_SHARED:
                return DocumentsContract.buildDocumentUri(STORAGE, "primary:FCL/.minecraft");
            case ZALITH:
            case POJAV:
            case AMETHYST:
                return DocumentsContract.buildDocumentUri(authority(),
                        Environment.getExternalStorageDirectory().getAbsolutePath() + "/Android/data/" + packageName
                                + "/files");
            default:
                return DocumentsContract.buildDocumentUri(STORAGE, "primary:");
        }
    }

    String label(Context context) {
        try {
            PackageManager manager = context.getPackageManager();
            return String.valueOf(manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)));
        } catch (PackageManager.NameNotFoundException missing) {
            return context.getString(name);
        }
    }
}
