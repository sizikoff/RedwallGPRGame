package com.amicus.redwallgprgame;

import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.SocketTimeoutException;

import okhttp3.ResponseBody;
import okio.BufferedSource;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatRepository {

    public interface StreamingListener {
        void onDelta(String contentPiece);
        void onUsage(int promptTokens, int completionTokens);
        void onCompleted();
        void onError(String userMessage, Throwable t);
    }

    public interface CompletionListener {
        void onCompleted(String content, int promptTokens, int completionTokens);
        void onError(String userMessage, Throwable t);
    }

    private final ChatGptApi api;

    public ChatRepository(ChatGptApi api) {
        this.api = api;
    }

    public void completeChat(GptRequest request, CompletionListener listener) {
        api.getResponse(request).enqueue(new Callback<GptResponse>() {
            @Override
            public void onResponse(Call<GptResponse> call, Response<GptResponse> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    listener.onError(shortHttpError(response.code()), null);
                    return;
                }

                GptResponse body = response.body();
                String content = "";
                int promptTokens = 0;
                int completionTokens = 0;

                if (body.getChoices() != null && !body.getChoices().isEmpty()
                        && body.getChoices().get(0).getMessage() != null) {
                    content = body.getChoices().get(0).getMessage().getContent();
                }
                if (body.getUsage() != null) {
                    promptTokens = body.getUsage().getPromptTokens();
                    completionTokens = body.getUsage().getCompletionTokens();
                }

                listener.onCompleted(content != null ? content : "", promptTokens, completionTokens);
            }

            @Override
            public void onFailure(Call<GptResponse> call, Throwable t) {
                listener.onError(shortNetworkError(t), t);
            }

            private String shortNetworkError(Throwable t) {
                if (t instanceof SocketTimeoutException) {
                    return "Превышено время ожидания ответа (" + ApiClient.TIMEOUT_SECONDS + " сек)";
                }
                if (t instanceof IOException) {
                    return "Проблемы с интернет-соединением";
                }
                String msg = t != null && t.getMessage() != null ? t.getMessage() : "Неизвестная сетевая ошибка";
                return "Ошибка сети: " + msg;
            }

            private String shortHttpError(int code) {
                switch (code) {
                    case 400: return "Некорректный запрос";
                    case 401: return "Ошибка авторизации. Проверьте API-ключ";
                    case 402: return "Недостаточно средств на счете";
                    case 422: return "Неверные параметры запроса";
                    case 429: return "Слишком много запросов. Подождите";
                    case 500: return "Ошибка сервера";
                    case 503: return "Сервер перегружен. Попробуйте позже";
                    default: return "Ошибка: " + code;
                }
            }
        });
    }

    public void streamChatCompletions(GptRequest request, StreamingListener listener) {
        api.getStreamingResponse(request).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    listener.onError(shortHttpError(response.code()), null);
                    logErrorDetails(response);
                    return;
                }

                ResponseBody body = response.body();
                BufferedSource source = body.source();

                new Thread(() -> {
                    try {
                        while (!source.exhausted()) {
                            String line = source.readUtf8Line();
                            if (line == null) break;
                            if (line.isEmpty()) continue;

                            if (!line.startsWith("data: ")) continue;

                            String jsonData = line.substring(6);
                            if ("[DONE]".equals(jsonData)) {
                                listener.onCompleted();
                                continue;
                            }

                            try {
                                JSONObject jsonObject = new JSONObject(jsonData);

                                if (jsonObject.has("choices") && !jsonObject.getJSONArray("choices").isNull(0)) {
                                    JSONObject choice = jsonObject.getJSONArray("choices").getJSONObject(0);
                                    if (choice.has("delta") && choice.getJSONObject("delta").has("content")) {
                                        String contentPiece = choice.getJSONObject("delta").getString("content");
                                        if (contentPiece != null && !contentPiece.isEmpty()) {
                                            listener.onDelta(contentPiece);
                                        }
                                    }
                                }

                                if (jsonObject.has("usage")) {
                                    JSONObject usage = jsonObject.getJSONObject("usage");
                                    int promptTokens = usage.optInt("prompt_tokens", 0);
                                    int completionTokens = usage.optInt("completion_tokens", 0);
                                    listener.onUsage(promptTokens, completionTokens);
                                }
                            } catch (JSONException e) {
                                Log.e("JSON_ERROR", "Error parsing streaming response: " + e.getMessage());
                            }
                        }
                    } catch (IOException e) {
                        listener.onError(shortNetworkError(e), e);
                    } finally {
                        try {
                            body.close();
                        } catch (Exception ignored) {}
                    }
                }).start();
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                listener.onError(shortNetworkError(t), t);
            }

            private String shortNetworkError(Throwable t) {
                if (t instanceof SocketTimeoutException) {
                    return "Превышено время ожидания ответа (" + ApiClient.TIMEOUT_SECONDS + " сек)";
                }
                if (t instanceof IOException) {
                    return "Проблемы с интернет-соединением";
                }
                String msg = t != null && t.getMessage() != null ? t.getMessage() : "Неизвестная сетевая ошибка";
                return "Ошибка сети: " + msg;
            }

            private String shortHttpError(int code) {
                switch (code) {
                    case 400: return "Некорректный запрос";
                    case 401: return "Ошибка авторизации. Проверьте API-ключ";
                    case 402: return "Недостаточно средств на счете";
                    case 422: return "Неверные параметры запроса";
                    case 429: return "Слишком много запросов. Подождите";
                    case 500: return "Ошибка сервера";
                    case 503: return "Сервер перегружен. Попробуйте позже";
                    default: return "Ошибка: " + code;
                }
            }

            private void logErrorDetails(Response<ResponseBody> response) {
                try {
                    String details = response.errorBody() != null ? response.errorBody().string() : "Нет деталей";
                    Log.e("API_ERROR", "Код: " + response.code() + "\nДетали: " + details);
                } catch (IOException e) {
                    Log.e("API_ERROR", "Ошибка чтения тела ошибки", e);
                }
            }
        });
    }
}

