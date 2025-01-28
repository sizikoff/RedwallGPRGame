package com.amicus.redwallgprgame;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private ChatViewModel viewModel;
    private MessageAdapter adapter;

    private List<Message> messageHistory = new ArrayList<>();
    private static final int CONTEXT_LIMIT = 3; // Лимит сообщений для контекста

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        viewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        RecyclerView recyclerView = findViewById(R.id.recycler_view);
        adapter = new MessageAdapter(new ArrayList<>());
        EditText editTextMessage = findViewById(R.id.edit_text_message);
        Button buttonSend = findViewById(R.id.button_send);
        recyclerView.setAdapter(adapter);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        viewModel.getMessages().observe(this, messages -> {
            adapter.updateMessages(messages); // Обновляем данные адаптера
            recyclerView.scrollToPosition(messages.size() - 1); // Прокручиваем к последнему сообщению
        });

        buttonSend.setOnClickListener(v -> {
            String userMessage = editTextMessage.getText().toString();
            if (!userMessage.isEmpty()) {
                viewModel.sendMessage(userMessage);
                editTextMessage.setText("");
            }
        });
    }
}
