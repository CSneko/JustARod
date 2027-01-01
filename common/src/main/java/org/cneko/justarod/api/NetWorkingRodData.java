package org.cneko.justarod.api;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class NetWorkingRodData {
    public static final String URL = "https://api.justarod.cneko.org/v0/get/"; // 看我偷偷改速度把你草四~~
    public static int SPEED = 1;
    public static int MAX_DAMAGE = 1000;

    public static void init() {
        update();
    }

    public static void update() {
        // 用普通线程执行异步 HTTP 请求
        new Thread(() -> {
            try {
                HttpClient client = HttpClient.newHttpClient();
                HttpRequest request = HttpRequest.newBuilder(URI.create(URL))
                        .GET()
                        .build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
                MAX_DAMAGE = json.get("max_damage").getAsInt();
                SPEED = json.get("speed").getAsInt();
            } catch (Exception e) {
                // 请求失败时保持默认值即可，不影响游戏
            }
            if (MAX_DAMAGE == 0) {
                MAX_DAMAGE = 1000;
            }
            if (SPEED == 0) {
                SPEED = 1;
            }
        }).start();
    }
}
