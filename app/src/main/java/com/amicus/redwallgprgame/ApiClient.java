package com.amicus.redwallgprgame;

import android.util.Log;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient {
     static final int TIMEOUT_SECONDS = 30;
    // Заменяем URL и добавляем необходимые заголовки
    private static final String BASE_URL = "https://api.deepseek.com/";
    private static final String API_KEY = "sk-e2c124c79d794ca891345c62e5f06567"; // Замените на реальный ключ!

    public static ChatGptApi create() {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)

                .addInterceptor(chain -> {
                    Request original = chain.request();
                    Request.Builder requestBuilder = original.newBuilder()
                            .header("Authorization", "Bearer " + API_KEY)
                            //.header("HTTP-Referer", "https://your-domain.com") // Обязательный заголовок
                            .header("Content-Type", "application/json");

                    Request request = requestBuilder.build();
                    return chain.proceed(request);
                })
                .addInterceptor(new RetryInterceptor(2))
                .addInterceptor(new HttpLoggingInterceptor(message -> Log.d("HTTP", message))
                        .setLevel(HttpLoggingInterceptor.Level.BODY))
                .build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        return retrofit.create(ChatGptApi.class);
    }
}
