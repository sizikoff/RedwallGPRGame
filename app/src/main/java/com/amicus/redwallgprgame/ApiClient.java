package com.amicus.redwallgprgame;

import android.util.Log;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient {
    private static final String BASE_URL = "https://api.openai.com/";
    private static final String API_KEY = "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";

    public static ChatGptApi create() {
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    Request request = chain.request().newBuilder()
                            .addHeader("Authorization", "Bearer " + API_KEY)
                            .build();
                    return chain.proceed(request);
                })
                .addInterceptor(new HttpLoggingInterceptor(message -> Log.d("HTTP", message))
                        .setLevel(HttpLoggingInterceptor.Level.BODY)) // Уровень BODY показывает всё: заголовки и тело
                .build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        return retrofit.create(ChatGptApi.class);
    }
}
