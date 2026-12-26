package com.kitesol.app;

import android.app.Activity;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Five built-in ambient tracks plus user imports that must be named before use. */
public final class MusicBank {
    public static final class Track {
        public final String id, name;
        public final boolean user;
        public Track(String id, String name, boolean user) { this.id = id; this.name = name; this.user = user; }
    }

    public static final Track[] BUILTIN = new Track[]{
            new Track("b1", "长夜将尽", false),
            new Track("b2", "灰塔", false),
            new Track("b3", "雪线", false),
            new Track("b4", "诀别之后", false),
            new Track("b5", "归途无人", false),
    };

    private static final int[] RAW = {R.raw.m1, R.raw.m2, R.raw.m3, R.raw.m4, R.raw.m5};

    public static List<Track> all(Context c) {
        List<Track> list = new ArrayList<>();
        for (Track t : BUILTIN) list.add(t);
        list.addAll(user(c));
        return list;
    }

    public static List<Track> user(Context c) {
        List<Track> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                    .getString("music_user", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                list.add(new Track(o.optString("id"), o.optString("name"), true));
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static String nameOf(Context c, String id) {
        if (id == null || id.isEmpty()) return "无";
        for (Track t : all(c)) if (t.id.equals(id)) return t.name;
        return "无";
    }

    /** Copies the picked document into app storage and remembers the user-given name. */
    public static String addUser(Context c, Uri uri, String name) throws Exception {
        File dir = new File(c.getFilesDir(), "music");
        if (!dir.exists()) dir.mkdirs();
        String id = "u" + System.currentTimeMillis();
        File out = new File(dir, id + ".audio");
        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new IllegalStateException("无法读取该文件");
        FileOutputStream fos = new FileOutputStream(out);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        fos.close();
        in.close();

        JSONArray a;
        try { a = new JSONArray(c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                .getString("music_user", "[]")); } catch (Exception e) { a = new JSONArray(); }
        JSONObject o = new JSONObject();
        o.put("id", id).put("name", name).put("path", out.getAbsolutePath());
        a.put(o);
        c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                .putString("music_user", a.toString()).apply();
        return id;
    }

    public static void removeUser(Context c, String id) {
        JSONArray a;
        try { a = new JSONArray(c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                .getString("music_user", "[]")); } catch (Exception e) { return; }
        JSONArray keep = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            if (o.optString("id").equals(id)) {
                File f = new File(o.optString("path"));
                if (f.exists()) f.delete();
            } else {
                keep.put(o);
            }
        }
        c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                .putString("music_user", keep.toString()).apply();
    }

    /** Single global player, always restarted per conversation switch. */
    public static final class Player {
        private MediaPlayer mp;
        private String playingId = "";

        public void play(Activity a, String id) {
            if (id == null) id = "";
            if (id.equals(playingId) && mp != null && mp.isPlaying()) return;
            stop();
            if (id.isEmpty()) return;
            try {
                mp = new MediaPlayer();
                mp.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                if (id.startsWith("b")) {
                    int idx = Integer.parseInt(id.substring(1)) - 1;
                    if (idx < 0 || idx >= RAW.length) return;
                    mp.setDataSource(a.getResources().openRawResourceFd(RAW[idx]));
                } else {
                    String abs = pathOf(a, id);
                    if (abs == null) return;
                    mp.setDataSource(abs);
                }
                mp.setLooping(true);
                mp.setVolume(0.22f, 0.22f);
                mp.prepare();
                mp.start();
                playingId = id;
            } catch (Exception e) {
                stop();
            }
        }

        private static String pathOf(Context c, String id) {
            try {
                JSONArray a = new JSONArray(c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                        .getString("music_user", "[]"));
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    if (o.optString("id").equals(id)) return o.optString("path");
                }
            } catch (Exception ignored) {}
            return null;
        }

        public void stop() {
            if (mp != null) {
                try { mp.stop(); } catch (Exception ignored) {}
                try { mp.release(); } catch (Exception ignored) {}
                mp = null;
            }
            playingId = "";
        }

        public String current() { return playingId; }
    }
}
