package com.amicus.redwallgprgame;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;
import retrofit2.http.Streaming;

public interface ChatGptApi {
    @POST("v1/chat/completions")
    Call<GptResponse> getResponse(@Body GptRequest request);

    @POST("v1/chat/completions")
    @Streaming
    Call<ResponseBody> getStreamingResponse(@Body GptRequest request);
}