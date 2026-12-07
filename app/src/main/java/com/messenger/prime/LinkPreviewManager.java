package com.messenger.prime;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class LinkPreviewManager {

    private static final String TAG = "LinkPreviewManager";
    private static LinkPreviewManager instance;

    public static class LinkPreviewData {
        public String url;
        public String domain;
        public String title;
        public String description;
        public String imageUrl;

        // Music platform link fields
        public boolean isMusic;
        public String musicPlatform;
        public String musicTitle;
        public String musicArtist;
        public String musicStreamUrl;
        public long musicDurationMs;
        public boolean isMusicPreview;
    }

    public interface Callback {
        void onDataLoaded(LinkPreviewData data);
    }

    private final LruCache<String, LinkPreviewData> cache = new LruCache<>(200);
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .followRedirects(true)
            .build();

    public static synchronized LinkPreviewManager getInstance() {
        if (instance == null) {
            instance = new LinkPreviewManager();
        }
        return instance;
    }

    private LinkPreviewManager() {}

    public void fetchPreview(String rawUrl, Callback callback) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) return;

        final String formattedUrl = rawUrl.startsWith("http") ? rawUrl : "https://" + rawUrl;

        // Check LRU Cache first for instant, lag-free loading
        LinkPreviewData cached = cache.get(formattedUrl);
        if (cached != null) {
            if (callback != null) {
                callback.onDataLoaded(cached);
            }
            return;
        }

        // Return fallback immediately while fetching OpenGraph asynchronously
        if (callback != null) {
            LinkPreviewData fallback = createFallbackData(formattedUrl);
            callback.onDataLoaded(fallback);
        }

        // Fetch OpenGraph in background thread safely
        executor.execute(() -> {
            LinkPreviewData data = parseOpenGraph(formattedUrl);
            if (data != null) {
                cache.put(formattedUrl, data);
                mainHandler.post(() -> {
                    if (callback != null) {
                        callback.onDataLoaded(data);
                    }
                });
            }
        });
    }

    private LinkPreviewData parseOpenGraph(String urlString) {
        try {
            URL url = new URL(urlString);
            String host = url.getHost().toLowerCase(Locale.ROOT);
            String lowerUrl = urlString.toLowerCase(Locale.ROOT);

            // Direct Image URL detection
            if (lowerUrl.matches(".*\\.(jpg|jpeg|png|gif|webp|svg|bmp)(\\?.*)?$")) {
                LinkPreviewData data = new LinkPreviewData();
                data.url = urlString;
                data.domain = host;
                data.title = extractFilenameFromUrl(urlString);
                data.description = "Изображение";
                data.imageUrl = urlString;
                return data;
            }

            // Direct Video URL detection
            if (lowerUrl.matches(".*\\.(mp4|webm|mkv|mov|avi|3gp)(\\?.*)?$")) {
                LinkPreviewData data = new LinkPreviewData();
                data.url = urlString;
                data.domain = host;
                data.title = extractFilenameFromUrl(urlString);
                data.description = "Видеофайл";
                return data;
            }

            // Music platform links (Spotify, Apple Music, Deezer, SoundCloud, Bandcamp, Yandex, VK, YouTube Music, Direct Audio)
            ExternalMusicSupport.ParsedMusicLink parsedMusic = ExternalMusicSupport.parseMusicUrl(urlString);
            if (parsedMusic != null) {
                ExternalMusicSupport.ResolvedMusicTrack resolved = ExternalMusicSupport.resolveMusicLink(urlString);
                if (resolved != null) {
                    return toMusicPreviewData(urlString, host, resolved);
                }
            }

            // YouTube special oEmbed handler
            if (host.contains("youtube.com") || host.contains("youtu.be")) {
                return parseYouTubePreview(urlString);
            }

            Request request = new Request.Builder()
                    .url(urlString)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36")
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    return createFallbackData(urlString);
                }

                String contentType = response.header("Content-Type");
                if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
                    LinkPreviewData data = new LinkPreviewData();
                    data.url = urlString;
                    data.domain = host;
                    data.title = extractFilenameFromUrl(urlString);
                    data.description = "Изображение";
                    data.imageUrl = urlString;
                    return data;
                }
                if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("audio/")) {
                    LinkPreviewData data = new LinkPreviewData();
                    data.url = urlString;
                    data.domain = host;
                    String fileTitle = extractFilenameFromUrl(urlString);
                    data.title = fileTitle;
                    data.description = host;
                    data.isMusic = true;
                    data.musicPlatform = ExternalMusicSupport.MusicPlatform.DIRECT_AUDIO.getDisplayName();
                    data.musicTitle = fileTitle;
                    data.musicArtist = host;
                    data.musicStreamUrl = urlString;
                    data.isMusicPreview = false;
                    return data;
                }

                String html = response.body().string();
                Document doc = Jsoup.parse(html, urlString);

                LinkPreviewData data = new LinkPreviewData();
                data.url = urlString;
                data.domain = host;

                // Extract OpenGraph / Twitter / Standard Meta Tags with Jsoup
                data.title = getMetaTagContent(doc, "og:title", "twitter:title");
                if (data.title == null || data.title.isEmpty()) {
                    data.title = doc.title();
                }
                if (data.title == null || data.title.isEmpty()) {
                    data.title = host;
                }

                data.description = getMetaTagContent(doc, "og:description", "twitter:description", "description");

                data.imageUrl = getMetaTagContent(doc, "og:image", "og:image:secure_url", "twitter:image", "twitter:image:src");
                if (data.imageUrl == null || data.imageUrl.isEmpty()) {
                    Element itempropImg = doc.selectFirst("meta[itemprop=image]");
                    if (itempropImg != null) {
                        data.imageUrl = itempropImg.attr("content");
                    }
                }
                if (data.imageUrl == null || data.imageUrl.isEmpty()) {
                    Element linkImg = doc.selectFirst("link[rel=image_src]");
                    if (linkImg != null) {
                        data.imageUrl = linkImg.attr("href");
                    }
                }
                if (data.imageUrl != null && !data.imageUrl.isEmpty()) {
                    data.imageUrl = data.imageUrl.trim();
                    try {
                        data.imageUrl = new URL(url, data.imageUrl).toString();
                    } catch (Exception ignored) {
                        if (data.imageUrl.startsWith("//")) {
                            data.imageUrl = "https:" + data.imageUrl;
                        } else if (data.imageUrl.startsWith("/")) {
                            data.imageUrl = "https://" + host + data.imageUrl;
                        }
                    }
                }

                return data;
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to parse OpenGraph via Jsoup for " + urlString + ": " + e.getMessage());
            return createFallbackData(urlString);
        }
    }

    private String getMetaTagContent(Document doc, String... keys) {
        for (String key : keys) {
            Elements elements = doc.select("meta[property='" + key + "'], meta[name='" + key + "']");
            for (Element element : elements) {
                String content = element.attr("content");
                if (content != null && !content.trim().isEmpty()) {
                    return content.trim();
                }
            }
        }
        return null;
    }

    private LinkPreviewData parseYouTubePreview(String urlString) {
        ExternalVideoSupport.ParsedExternalVideo parsed = ExternalVideoSupport.parseVideoUrl(urlString);
        String fallbackThumb = (parsed != null && parsed.getVideoId() != null && !parsed.getVideoId().isEmpty())
                ? "https://i.ytimg.com/vi/" + parsed.getVideoId() + "/hqdefault.jpg"
                : "";
        try {
            String oembedUrl = "https://www.youtube.com/oembed?url=" + java.net.URLEncoder.encode(urlString, "UTF-8") + "&format=json";
            Request request = new Request.Builder().url(oembedUrl).build();
            try (Response response = httpClient.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String jsonStr = response.body().string();
                    org.json.JSONObject json = new org.json.JSONObject(jsonStr);
                    LinkPreviewData data = new LinkPreviewData();
                    data.url = urlString;
                    data.domain = "youtube.com";
                    data.title = json.optString("title", "YouTube");
                    data.description = json.optString("author_name", "");
                    String thumb = json.optString("thumbnail_url", "");
                    data.imageUrl = !thumb.isEmpty() ? thumb : fallbackThumb;
                    return data;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to parse YouTube oEmbed for " + urlString + ": " + e.getMessage());
        }
        LinkPreviewData fallback = createFallbackData(urlString);
        if (!fallbackThumb.isEmpty()) {
            fallback.domain = "youtube.com";
            fallback.title = "YouTube";
            fallback.imageUrl = fallbackThumb;
        }
        return fallback;
    }

    private LinkPreviewData toMusicPreviewData(String originalUrl, String fallbackHost, ExternalMusicSupport.ResolvedMusicTrack resolved) {
        LinkPreviewData data = new LinkPreviewData();
        data.url = resolved.getOriginalUrl() != null && !resolved.getOriginalUrl().isEmpty()
                ? resolved.getOriginalUrl()
                : originalUrl;
        try {
            data.domain = new URL(data.url).getHost();
        } catch (Exception e) {
            data.domain = fallbackHost;
        }
        data.isMusic = true;
        data.musicPlatform = resolved.getPlatform().getDisplayName();
        data.musicTitle = resolved.getTitle();
        data.musicArtist = resolved.getArtist();
        data.musicStreamUrl = resolved.getStreamUrl();
        data.musicDurationMs = resolved.getDurationMs();
        data.isMusicPreview = resolved.isPreview();
        data.title = resolved.getTitle();
        data.description = resolved.getArtist();
        data.imageUrl = resolved.getCoverUrl();
        return data;
    }

    private LinkPreviewData createFallbackData(String urlString) {
        LinkPreviewData data = new LinkPreviewData();
        data.url = urlString;
        try {
            data.domain = new URL(urlString).getHost();
        } catch (Exception e) {
            data.domain = urlString;
        }
        ExternalMusicSupport.ParsedMusicLink parsedMusic = ExternalMusicSupport.parseMusicUrl(urlString);
        if (parsedMusic != null) {
            data.isMusic = true;
            data.musicPlatform = parsedMusic.getPlatform().getDisplayName();
            data.musicTitle = data.musicPlatform;
            data.musicArtist = data.domain;
            if (parsedMusic.getPlatform() == ExternalMusicSupport.MusicPlatform.DIRECT_AUDIO) {
                String fn = extractFilenameFromUrl(urlString);
                data.musicTitle = fn;
                data.musicStreamUrl = urlString;
            }
            data.title = data.musicTitle;
            data.description = data.domain;
        } else {
            data.title = data.domain;
        }
        return data;
    }

    private String extractFilenameFromUrl(String urlString) {
        try {
            URL url = new URL(urlString);
            String path = url.getPath();
            if (path != null && !path.isEmpty()) {
                int lastSlash = path.lastIndexOf('/');
                if (lastSlash != -1 && lastSlash < path.length() - 1) {
                    return path.substring(lastSlash + 1);
                }
            }
            return url.getHost();
        } catch (Exception e) {
            return urlString;
        }
    }
}
