package com.phongkham.app.activities.admin;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.adapters.AuditLogAdapter;
import com.phongkham.app.models.AuditLog;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.network.TcpClient;

import org.json.JSONObject;

import java.util.List;

public class AdminAuditLogsActivity extends AppCompatActivity {
    private ImageView ivBack;
    private RecyclerView rvAdminAuditLogs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_audit_logs);

        initViews();
        loadAuditLogs();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        rvAdminAuditLogs = findViewById(R.id.rvAdminAuditLogs);

        ivBack.setOnClickListener(v -> finish());
        rvAdminAuditLogs.setLayoutManager(new LinearLayoutManager(this));
    }

    private void loadAuditLogs() {
        TcpClient.sendRequest("GET_AUDIT_LOGS", new JSONObject(), new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                List<AuditLog> list = ClinicSocketService.readAuditLogs(response.optJSONArray("data"));
                rvAdminAuditLogs.setAdapter(new AuditLogAdapter(AdminAuditLogsActivity.this, list));
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminAuditLogsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
}
