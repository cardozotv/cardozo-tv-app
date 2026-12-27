package com.cardozotv.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Datos en memoria: catálogo, perfiles y lo que guarda cada perfil. */
final class Repo {
    /** Un elemento de "Continuar viendo". */
    static final class Resume {
        final Models.Title title;
        final Models.Episode episode;
        final int position;
        final float fraction;

        Resume(Models.Title t, Models.Episode e, int position, float fraction) {
            title = t;
            episode = e;
            this.position = position;
            this.fraction = fraction;
        }
    }

    static volatile List<Models.Title> titles = new ArrayList<>();
    static volatile List<Models.Genre> genres = new ArrayList<>();
    static volatile List<Models.Profile> profiles = new ArrayList<>();
    static volatile List<Models.Avatar> avatars = new ArrayList<>();
    static volatile List<Models.Channel> channels = new ArrayList<>();
    /** Puntaje de cada título entre todos los perfiles, para el TOP 10. */
    private static volatile Map<String, Integer> scores = new HashMap<>();

    static Models.Profile current;
    // Del perfil actual. Lo más reciente va primero.
    private static final List<Models.Progress> progress = new ArrayList<>();
    static final List<String> myList = new ArrayList<>();
    static final List<String> liked = new ArrayList<>();
    static final List<String> disliked = new ArrayList<>();

    /** Un solo hilo para escribir, así los cambios llegan en orden. */
    private static final ExecutorService writes = Executors.newSingleThreadExecutor();

    static void loadProfiles() throws IOException, JSONException {
        JSONArray a = Api.select("avatars", "select=*&order=sort_order,id");
        List<Models.Avatar> av = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) av.add(new Models.Avatar(a.getJSONObject(i)));
        avatars = av;
        JSONArray p = Api.select("profiles", "select=id,name,avatar_id,has_pin&order=created_at");
        List<Models.Profile> pr = new ArrayList<>();
        for (int i = 0; i < p.length(); i++) pr.add(new Models.Profile(p.getJSONObject(i)));
        profiles = pr;
    }

    static void loadCatalog() throws IOException, JSONException {
        JSONArray g = Api.select("genres", "select=id,name&order=name");
        List<Models.Genre> gl = new ArrayList<>();
        for (int i = 0; i < g.length(); i++) gl.add(new Models.Genre(g.getJSONObject(i)));
        JSONArray t = Api.select("titles",
                "select=*,title_genres(genre_id),seasons(number,episodes(*))&published=eq.true&order=created_at.desc,id");
        List<Models.Title> tl = new ArrayList<>();
        for (int i = 0; i < t.length(); i++) tl.add(new Models.Title(t.getJSONObject(i)));
        List<Models.Channel> cl = new ArrayList<>();
        try {
            JSONArray c = Api.select("channels", "select=*&published=eq.true&order=sort_order,name,id");
            for (int i = 0; i < c.length(); i++) cl.add(new Models.Channel(c.getJSONObject(i)));
        } catch (Api.ApiException e) {
            // Si todavía no se creó la tabla de canales, la app sigue funcionando.
            if (e.code != 404) throw e;
        }
        genres = gl;
        titles = tl;
        channels = cl;
        loadScores();
    }

    /** Un punto por cada perfil que lo vio, más los "Me gusta" y menos los "No me gusta". */
    private static void loadScores() throws IOException, JSONException {
        Map<String, Integer> s = new HashMap<>();
        Set<String> counted = new HashSet<>();
        JSONArray seen = Api.select("watch_progress", "select=title_id,profile_id&order=id");
        for (int i = 0; i < seen.length(); i++) {
            JSONObject o = seen.getJSONObject(i);
            String id = o.getString("title_id");
            if (counted.add(id + o.getString("profile_id"))) add(s, id, 1);
        }
        JSONArray rated = Api.select("ratings", "select=title_id,value&order=profile_id,title_id");
        for (int i = 0; i < rated.length(); i++) {
            JSONObject o = rated.getJSONObject(i);
            add(s, o.getString("title_id"), o.getInt("value"));
        }
        scores = s;
    }

    private static void add(Map<String, Integer> map, String key, int value) {
        Integer old = map.get(key);
        map.put(key, (old == null ? 0 : old) + value);
    }

    /** Los 10 con más puntaje; si empatan, primero el más nuevo. */
    static List<Models.Title> top10(boolean series) {
        List<Models.Title> out = new ArrayList<>();
        for (Models.Title t : titles) if (t.series == series) out.add(t);
        final Map<String, Integer> s = scores;
        Collections.sort(out, new Comparator<Models.Title>() {
            public int compare(Models.Title a, Models.Title b) {
                Integer x = s.get(a.id), y = s.get(b.id);
                return (y == null ? 0 : y) - (x == null ? 0 : x);
            }
        });
        return out.size() > 10 ? new ArrayList<>(out.subList(0, 10)) : out;
    }

    static List<Models.Channel> channels(boolean sports) {
        List<Models.Channel> out = new ArrayList<>();
        for (Models.Channel c : channels) if (c.sports == sports) out.add(c);
        return out;
    }

    static void loadProfileData(Models.Profile p) throws IOException, JSONException {
        JSONArray pr = Api.select("watch_progress", "select=*&profile_id=eq." + p.id + "&order=updated_at.desc");
        JSONArray ml = Api.select("my_list", "select=title_id&profile_id=eq." + p.id + "&order=added_at.desc");
        JSONArray rt = Api.select("ratings", "select=title_id,value&profile_id=eq." + p.id + "&order=updated_at.desc");
        synchronized (Repo.class) {
            current = p;
            progress.clear();
            myList.clear();
            liked.clear();
            disliked.clear();
            for (int i = 0; i < pr.length(); i++) progress.add(new Models.Progress(pr.getJSONObject(i)));
            for (int i = 0; i < ml.length(); i++) myList.add(ml.getJSONObject(i).getString("title_id"));
            for (int i = 0; i < rt.length(); i++) {
                JSONObject o = rt.getJSONObject(i);
                (o.getInt("value") > 0 ? liked : disliked).add(o.getString("title_id"));
            }
        }
    }

    static Models.Title title(String id) {
        for (Models.Title t : titles) if (t.id.equals(id)) return t;
        return null;
    }

    static List<Models.Title> byIds(List<String> ids) {
        List<Models.Title> out = new ArrayList<>();
        for (String id : ids) {
            Models.Title t = title(id);
            if (t != null) out.add(t);
        }
        return out;
    }

    static String avatarUrl(int id) {
        for (Models.Avatar a : avatars) if (a.id == id) return a.url;
        return "";
    }

    static List<Models.Title> featured() {
        List<Models.Title> out = new ArrayList<>();
        for (Models.Title t : titles) if (t.featured) out.add(t);
        Collections.sort(out, new Comparator<Models.Title>() {
            public int compare(Models.Title a, Models.Title b) { return a.featuredOrder - b.featuredOrder; }
        });
        if (out.isEmpty()) out.addAll(titles);
        return out.size() > 8 ? new ArrayList<>(out.subList(0, 8)) : out;
    }

    /** Último avance guardado de un título (null si nunca se vio). */
    static synchronized Models.Progress latest(String titleId) {
        for (Models.Progress p : progress) if (p.titleId.equals(titleId)) return p;
        return null;
    }

    static synchronized Models.Progress progressOf(String titleId, String episodeId) {
        for (Models.Progress p : progress) {
            if (p.titleId.equals(titleId) && same(p.episodeId, episodeId)) return p;
        }
        return null;
    }

    private static boolean same(String a, String b) { return a == null ? b == null : a.equals(b); }

    /** Qué hay que reproducir al pulsar "Reproducir" o "Continuar". */
    static Resume resume(Models.Title t) {
        Models.Progress p = latest(t.id);
        if (!t.series) {
            if (p == null || p.completed) return new Resume(t, null, 0, 0);
            return new Resume(t, null, p.position, p.fraction());
        }
        List<Models.Episode> all = t.allEpisodes();
        if (all.isEmpty()) return null;
        if (p != null) {
            Models.Episode e = t.episode(p.episodeId);
            if (e != null) {
                if (!p.completed) return new Resume(t, e, p.position, p.fraction());
                Models.Episode next = t.nextAfter(e);
                if (next != null) {
                    Models.Progress np = progressOf(t.id, next.id);
                    boolean partial = np != null && !np.completed;
                    return new Resume(t, next, partial ? np.position : 0, partial ? np.fraction() : 0);
                }
            }
        }
        return new Resume(t, all.get(0), 0, 0);
    }

    /** true si el perfil lo empezó y todavía no lo terminó. */
    static synchronized boolean inProgress(Models.Title t) {
        Models.Progress p = latest(t.id);
        if (p == null || finished(t, p)) return false;
        return t.series || p.position > 0;
    }

    private static boolean finished(Models.Title t, Models.Progress p) {
        if (!p.completed) return false;
        if (!t.series) return true;
        Models.Episode e = t.episode(p.episodeId);
        return e != null && t.nextAfter(e) == null;
    }

    static synchronized List<Resume> continueWatching() {
        List<Resume> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Models.Progress p : progress) {
            if (!seen.add(p.titleId)) continue;
            Models.Title t = title(p.titleId);
            if (t == null || p.hidden || finished(t, p)) continue;
            Resume r = resume(t);
            if (r != null && (r.position > 0 || t.series)) out.add(r);
        }
        return out;
    }

    static synchronized List<Models.Title> watched() {
        List<Models.Title> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Models.Progress p : progress) {
            if (!seen.add(p.titleId)) continue;
            Models.Title t = title(p.titleId);
            if (t != null && finished(t, p)) out.add(t);
        }
        return out;
    }

    // ===== Cambios del perfil: primero en pantalla, después en Supabase =====

    private interface Write { void run() throws IOException, JSONException; }

    private static final Map<String, Write> pending = new HashMap<>();

    /** Guarda en orden; si falla (sin internet) se reintenta con el próximo cambio. */
    private static void save(final String key, final Write w) {
        synchronized (pending) { pending.put(key, w); }
        writes.execute(new Runnable() {
            public void run() { flush(); }
        });
    }

    private static void flush() {
        Map<String, Write> copy;
        synchronized (pending) { copy = new HashMap<>(pending); }
        for (Map.Entry<String, Write> e : copy.entrySet()) {
            try {
                e.getValue().run();
            } catch (Api.ApiException ex) {
                if (ex.code >= 500) continue;
            } catch (IOException ex) {
                continue;
            } catch (JSONException ex) {
                // Dato inválido: no tiene sentido reintentar.
            }
            synchronized (pending) {
                if (pending.get(e.getKey()) == e.getValue()) pending.remove(e.getKey());
            }
        }
    }

    static synchronized void saveProgress(Models.Title t, Models.Episode e, int position, int duration,
                                          boolean completed) {
        final String profile = current.id;
        final Models.Progress p = new Models.Progress();
        p.titleId = t.id;
        p.episodeId = e == null ? null : e.id;
        p.position = position;
        p.duration = duration;
        p.completed = completed;
        Models.Progress old = progressOf(p.titleId, p.episodeId);
        if (old != null) progress.remove(old);
        progress.add(0, p);
        save("progress:" + profile + p.titleId + p.episodeId, new Write() {
            public void run() throws IOException, JSONException {
                Api.upsert("watch_progress", "profile_id,title_id,episode_id", new JSONObject()
                        .put("profile_id", profile)
                        .put("title_id", p.titleId)
                        .put("episode_id", p.episodeId == null ? JSONObject.NULL : p.episodeId)
                        .put("position_seconds", p.position)
                        .put("duration_seconds", p.duration)
                        .put("completed", p.completed)
                        .put("hidden", false)
                        .put("updated_at", "now"));
            }
        });
    }

    static synchronized void hideFromContinue(final String titleId) {
        final String profile = current.id;
        for (Models.Progress p : progress) if (p.titleId.equals(titleId)) p.hidden = true;
        save("hide:" + profile + titleId, new Write() {
            public void run() throws IOException, JSONException {
                Api.patch("watch_progress", "profile_id=eq." + profile + "&title_id=eq." + titleId,
                        new JSONObject().put("hidden", true));
            }
        });
    }

    static synchronized void toggleMyList(final String titleId) {
        final String profile = current.id;
        final boolean add = !myList.remove(titleId);
        if (add) myList.add(0, titleId);
        save("list:" + profile + titleId, new Write() {
            public void run() throws IOException, JSONException {
                if (add) {
                    Api.upsert("my_list", "profile_id,title_id", new JSONObject()
                            .put("profile_id", profile).put("title_id", titleId));
                } else {
                    Api.delete("my_list", "profile_id=eq." + profile + "&title_id=eq." + titleId);
                }
            }
        });
    }

    /** value: 1 = Me gusta, -1 = No me gusta. Repetir la misma opción la desmarca. */
    static synchronized void rate(final String titleId, final int value) {
        final String profile = current.id;
        final boolean had = (value > 0 ? liked : disliked).contains(titleId);
        liked.remove(titleId);
        disliked.remove(titleId);
        if (!had) (value > 0 ? liked : disliked).add(0, titleId);
        save("rating:" + profile + titleId, new Write() {
            public void run() throws IOException, JSONException {
                if (had) {
                    Api.delete("ratings", "profile_id=eq." + profile + "&title_id=eq." + titleId);
                } else {
                    Api.upsert("ratings", "profile_id,title_id", new JSONObject()
                            .put("profile_id", profile).put("title_id", titleId)
                            .put("value", value).put("updated_at", "now"));
                }
            }
        });
    }

    private Repo() { }
}
