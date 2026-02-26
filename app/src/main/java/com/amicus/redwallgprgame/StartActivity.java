package com.amicus.redwallgprgame;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.List;

public class StartActivity extends AppCompatActivity {

    private static final int REQ_POST_NOTIFICATIONS = 100;

    private EditText nameEditText;
    private Spinner genderSpinner;
    private Spinner characterSpinner;
    private Button continueButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_start);

        requestNotificationPermissionIfNeeded();

        nameEditText = findViewById(R.id.nameEditText);
        genderSpinner = findViewById(R.id.genderSpinner);
        characterSpinner = findViewById(R.id.characterSpinner);
        continueButton = findViewById(R.id.continueButton);

        // Настроим spinner для выбора пола
        ArrayAdapter<CharSequence> genderAdapter = ArrayAdapter.createFromResource(this,
                R.array.gender_options, android.R.layout.simple_spinner_item);
        genderAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        genderSpinner.setAdapter(genderAdapter);

        // Настроим spinner для выбора персонажа
        List<String> characterNames = CharacterRepository.getAllCharacterNames();
        ArrayAdapter<String> characterAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, characterNames);
        characterAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        characterSpinner.setAdapter(characterAdapter);

        continueButton.setOnClickListener(v -> {
            String userName = nameEditText.getText().toString();
            if (!userName.isEmpty()) {
                String name = nameEditText.getText().toString();
                String gender = genderSpinner.getSelectedItem().toString();
                String selectedCharacterName = characterSpinner.getSelectedItem().toString();

                // Сохраняем имя, пол и выбранного персонажа в SharedPreferences
                SharedPreferences preferences = getSharedPreferences("user_data", MODE_PRIVATE);
                SharedPreferences.Editor editor = preferences.edit();
                editor.putString("name", name);
                editor.putString("gender", gender);
                editor.putString("selected_character", selectedCharacterName);
                editor.apply();

                // Переходим к следующему экрану
                Intent intent = new Intent(StartActivity.this, MainActivity.class);
                startActivity(intent);
                finish();
            } else {
                Toast.makeText(this, "Имя не должно быть пустым", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        ActivityCompat.requestPermissions(
                this,
                new String[]{Manifest.permission.POST_NOTIFICATIONS},
                REQ_POST_NOTIFICATIONS
        );
    }
}
