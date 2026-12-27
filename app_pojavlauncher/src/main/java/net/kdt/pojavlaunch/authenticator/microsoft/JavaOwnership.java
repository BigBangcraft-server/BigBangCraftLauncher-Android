package net.kdt.pojavlaunch.authenticator.microsoft;

import org.json.*;

public final class JavaOwnership {
    private JavaOwnership() {}

    /** Only called with the authenticated response from Minecraft Services. */
    public static boolean confirmed(String response) throws JSONException {
        JSONArray items = new JSONObject(response).getJSONArray("items");
        for (int i = 0; i < items.length(); ++i) {
            String name = items.getJSONObject(i).getString("name");
            if ("product_minecraft".equals(name) || "game_minecraft".equals(name)) return true;
        }
        return false;
    }
}
