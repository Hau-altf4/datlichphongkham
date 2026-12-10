package com.phongkham.app.activities.admin;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.phongkham.app.R;
import com.phongkham.app.network.TcpClient;

import org.json.JSONException;
import org.json.JSONObject;

public class AdminConfigSlotsActivity extends AppCompatActivity {
    private ImageView ivBack;
    private EditText etMaxPatientsPerSlot, etMinHoursCancel, etClinicName;
    private Button btnSaveConfig;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_config_slots);

        initViews();
        loadConfigs();
        setupListeners();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        etMaxPatientsPerSlot = findViewById(R.id.etMaxPatientsPerSlot);
        etMinHoursCancel = findViewById(R.id.etMinHoursCancel);
        etClinicName = findViewById(R.id.etClinicName);
        btnSaveConfig = findViewById(R.id.btnSaveConfig);
    }

    private void loadConfigs() {
        TcpClient.sendRequest("CLINIC_CONFIG_GET", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                JSONObject data = response.optJSONObject("data");
                if (data == null) return;
                etMaxPatientsPerSlot.setText(String.valueOf(data.optInt("maxPatientsPerSlot", 3)));
                etMinHoursCancel.setText(String.valueOf(data.optInt("minHoursCancel", 2)));
                etClinicName.setText(data.optString("clinicName", "Phòng Khám Tư Nhân Lê Lợi"));
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminConfigSlotsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());

        btnSaveConfig.setOnClickListener(v -> {
            String maxPatients = etMaxPatientsPerSlot.getText().toString().trim();
            String minHours = etMinHoursCancel.getText().toString().trim();
            String name = etClinicName.getText().toString().trim();

            if (maxPatients.isEmpty() || minHours.isEmpty() || name.isEmpty()) {
                Toast.makeText(this, "Vui lòng không để trống các trường cấu hình!", Toast.LENGTH_SHORT).show();
                return;
            }

            JSONObject data = new JSONObject();
            try {
                data.put("maxPatientsPerSlot", Integer.parseInt(maxPatients));
                data.put("minHoursCancel", Integer.parseInt(minHours));
                data.put("clinicName", name);
            } catch (NumberFormatException | JSONException ex) {
                Toast.makeText(this, "Giá trị số không hợp lệ!", Toast.LENGTH_SHORT).show();
                return;
            }

            TcpClient.sendRequest("CLINIC_CONFIG_SET", data, new TcpClient.ResponseCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(AdminConfigSlotsActivity.this, "Đã lưu cấu hình lên Server TCP thành công!", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onError(String message) {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(AdminConfigSlotsActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });
    }
}
