package com.phongkham.app.activities.admin;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.phongkham.app.R;
import com.phongkham.app.network.TcpClient;
import com.phongkham.app.utils.DateTimeUtils;

import org.json.JSONObject;

public class AdminReportsActivity extends AppCompatActivity {
    private ImageView ivBack;
    private TextView tvReportRevenue, tvReportTotal, tvReportCompleted, tvReportCancelled, tvReportNoShow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_reports);

        initViews();
        loadReports();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvReportRevenue = findViewById(R.id.tvReportRevenue);
        tvReportTotal = findViewById(R.id.tvReportTotal);
        tvReportCompleted = findViewById(R.id.tvReportCompleted);
        tvReportCancelled = findViewById(R.id.tvReportCancelled);
        tvReportNoShow = findViewById(R.id.tvReportNoShow);

        ivBack.setOnClickListener(v -> finish());
    }

    private void loadReports() {
        TcpClient.sendRequest("ADMIN_DASHBOARD_SUMMARY", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                JSONObject data = response.optJSONObject("data");
                if (data == null) return;
                tvReportRevenue.setText(DateTimeUtils.formatCurrency(data.optDouble("totalRevenue", 0)));
                tvReportTotal.setText(String.valueOf(data.optInt("totalAppointments", 0)));
                tvReportCompleted.setText(String.valueOf(data.optInt("completedAppointments", 0)));
                tvReportCancelled.setText(String.valueOf(data.optInt("cancelledAppointments", 0)));
                tvReportNoShow.setText(String.valueOf(data.optInt("noShowAppointments", 0)));
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminReportsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
}
