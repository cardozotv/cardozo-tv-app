package com.cardozotv.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

final class Models {
    static String str(JSONObject o, String key) { return o.isNull(key) ? "" : o.optString(key); }

    static final class Genre {
        final long id;
        final String name;
        Genre(JSONObject o) { id = o.optLong("id"); name = str(o, "name"); }
    }

    static final class Episode {
        final String id, name, thumb, video;
        /** «Omitir intro»: desde y hasta qué segundo. introEnd 0 = sin intro. */
        final int introStart, introEnd;
        final int number, seasonNumber, credits;

        Episode(JSONObject o, int season) {
            id = str(o, "id");
            name = str(o, "name");
            thumb = str(o, "thumbnail_url");
            video = str(o, "video_url");
            number = o.optInt("number");
            credits = o.optInt("credits_start_seconds", 0);
            introStart = o.optInt("intro_start_seconds", 0);
            introEnd = o.optInt("intro_end_seconds", 0);
            seasonNumber = season;
        }

        String label() {
            String base = "Episodio " + (number < 10 ? "0" : "") + number;
            return name.length() == 0 ? base : base + " · " + name;
        }
    }

    static final class Season {
        final int number;
        final List<Episode> episodes = new ArrayList<>();

        Season(JSONObject o) {
            number = o.optInt("number");
            JSONArray list = o.optJSONArray("episodes");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) episodes.add(new Episode(list.optJSONObject(i), number));
            }
            Collections.sort(episodes, new Comparator<Episode>() {
                public int compare(Episode a, Episode b) { return a.number - b.number; }
            });
        }
    }

    /** Netflix, Disney+... (las tarjetas de Inicio). */
    static final class Platform {
        final long id;
        final String name, image;
        Platform(JSONObject o) { id = o.optLong("id"); name = str(o, "name"); image = str(o, "image_url"); }
    }

    static final class Title {
        final String id, title, synopsis, age, video, card, banner, created, trailer, background;
        final long platform;
        final int top; // puesto en el TOP 10; 0 = no está
        final boolean series, featured, release;
        final int year, minutes, credits, featuredOrder;
        final List<Long> genres = new ArrayList<>();
        final List<Season> seasons = new ArrayList<>();

        Title(JSONObject o) {
            id = str(o, "id");
            title = str(o, "title");
            synopsis = str(o, "synopsis");
            age = str(o, "age_rating");
            video = str(o, "video_url");
            card = str(o, "card_image_url");
            banner = str(o, "banner_image_url");
            series = "series".equals(o.optString("type"));
            featured = o.optBoolean("is_featured");
            release = o.optBoolean("is_release");
            year = o.optInt("year", 0);
            minutes = o.optInt("duration_minutes", 0);
            credits = o.optInt("credits_start_seconds", 0);
            created = str(o, "created_at");
            trailer = str(o, "trailer_url");
            background = str(o, "background_url");
            platform = o.optLong("platform_id", 0);
            top = o.optInt("top_position", 0);
            featuredOrder = o.optInt("featured_order", 999);
            JSONArray g = o.optJSONArray("title_genres");
            if (g != null) {
                for (int i = 0; i < g.length(); i++) genres.add(g.optJSONObject(i).optLong("genre_id"));
            }
            JSONArray s = o.optJSONArray("seasons");
            if (s != null) {
                for (int i = 0; i < s.length(); i++) {
                    Season season = new Season(s.optJSONObject(i));
                    if (!season.episodes.isEmpty()) seasons.add(season);
                }
            }
            Collections.sort(seasons, new Comparator<Season>() {
                public int compare(Season a, Season b) { return a.number - b.number; }
            });
        }

        List<Episode> allEpisodes() {
            List<Episode> all = new ArrayList<>();
            for (Season s : seasons) all.addAll(s.episodes);
            return all;
        }

        Episode episode(String episodeId) {
            for (Episode e : allEpisodes()) if (e.id.equals(episodeId)) return e;
            return null;
        }

        Episode nextAfter(Episode current) {
            List<Episode> all = allEpisodes();
            for (int i = 0; i < all.size() - 1; i++) {
                if (all.get(i).id.equals(current.id)) return all.get(i + 1);
            }
            return null;
        }

        String cardImage() { return card.length() > 0 ? card : banner; }

        String bannerImage() { return banner.length() > 0 ? banner : card; }
    }

    /** Canal en vivo, de televisión o de deportes. */
    static final class Channel {
        final String name, image, video;
        final boolean sports;

        Channel(JSONObject o) {
            name = str(o, "name");
            image = str(o, "image_url");
            video = str(o, "video_url");
            sports = "sports".equals(o.optString("kind"));
        }
    }

    static final class Profile {
        final String id, name;
        final int avatar;
        final boolean hasPin;

        Profile(JSONObject o) {
            id = str(o, "id");
            name = str(o, "name");
            avatar = o.optInt("avatar_id");
            hasPin = o.optBoolean("has_pin");
        }
    }

    static final class Avatar {
        final int id;
        final String url;

        Avatar(JSONObject o) {
            id = o.optInt("id");
            url = Config.URL + "/storage/v1/object/public/avatars/" + str(o, "image_path");
        }
    }

    static final class Progress {
        String titleId, episodeId;
        int position, duration;
        boolean completed, hidden;

        Progress() { }

        Progress(JSONObject o) {
            titleId = str(o, "title_id");
            episodeId = o.isNull("episode_id") ? null : o.optString("episode_id");
            position = o.optInt("position_seconds");
            duration = o.optInt("duration_seconds");
            completed = o.optBoolean("completed");
            hidden = o.optBoolean("hidden");
        }

        float fraction() { return duration <= 0 ? 0 : Math.min(1f, position / (float) duration); }
    }

    private Models() { }
}
