package com.amicus.redwallgprgame;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

public interface ChatGptApi {
    @POST("v1/chat/completions")
    Call<GptResponse> getResponse(@Body GptRequest request);
}
