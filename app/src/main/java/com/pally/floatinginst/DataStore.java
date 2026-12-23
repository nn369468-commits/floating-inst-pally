package com.pally.floatinginst;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Bookmarks and quick links, kept on the device only. */
public final class DataStore {

    public static class Item {
        public final String name;
        public final String url;

        public Item(String name, String url) {
            this.name = name;
            this.url = url;
        }
    }

    private static final String PREF = "floating_inst_data";
    private static final String KEY_BOOKMARKS = "bookmarks";
    private static final String KEY_LINKS = "links";
    private static final int MAX = 100;

    private DataStore() {}

    private static List<Item> read(Context c, String key) {
        List<Item> out = new ArrayList<>();
        try {
            SharedPreferences p = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            JSONArray arr = new JSONArray(p.getString(key, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String u = o.optString("u", "");
                if (u.isEmpty()) continue;
                out.add(new Item(o.optString("n", u), u));
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static void write(Context c, String key, List<Item> items) {
        JSONArray arr = new JSONArray();
        try {
            for (Item it : items) {
                JSONObject o = new JSONObject();
                o.put("n", it.name);
                o.put("u", it.url);
                arr.put(o);
            }
        } catch (Exception ignored) {}
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(key, arr.toString()).apply();
    }

    public static synchronized List<Item> bookmarks(Context c) {
        return read(c, KEY_BOOKMARKS);
    }

    public static synchronized boolean addBookmark(Context c, String name, String url) {
        if (url == null || url.isEmpty()) return false;
        List<Item> list = read(c, KEY_BOOKMARKS);
        for (Item it : list) if (it.url.equals(url)) return false;
        list.add(0, new Item(name == null || name.isEmpty() ? url : name, url));
        while (list.size() > MAX) list.remove(list.size() - 1);
        write(c, KEY_BOOKMARKS, list);
        return true;
    }

    public static synchronized void removeBookmark(Context c, String url) {
        List<Item> list = read(c, KEY_BOOKMARKS);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).url.equals(url)) list.remove(i);
        write(c, KEY_BOOKMARKS, list);
    }

    public static synchronized void clearBookmarks(Context c) {
        write(c, KEY_BOOKMARKS, new ArrayList<Item>());
    }

    public static synchronized List<Item> links(Context c) {
        return read(c, KEY_LINKS);
    }

    public static synchronized void addLink(Context c, String name, String url) {
        if (url == null || url.isEmpty()) return;
        List<Item> list = read(c, KEY_LINKS);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).url.equals(url)) list.remove(i);
        list.add(0, new Item(name == null || name.isEmpty() ? url : name, url));
        while (list.size() > MAX) list.remove(list.size() - 1);
        write(c, KEY_LINKS, list);
    }

    public static synchronized void removeLink(Context c, String url) {
        List<Item> list = read(c, KEY_LINKS);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).url.equals(url)) list.remove(i);
        write(c, KEY_LINKS, list);
    }
}
