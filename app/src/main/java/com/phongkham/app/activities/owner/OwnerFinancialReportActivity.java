package com.phongkham.app.activities.owner;

import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.phongkham.app.R;
import com.phongkham.app.network.TcpClient;
import com.phongkham.app.utils.DateTimeUtils;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;

public class OwnerFinancialReportActivity extends AppCompatActivity {
    private ImageView ivBack;
    private TextView tvReportRevenueTotal, tvReportDoctorPayout, tvReportNetProfit;
    private TextView tvBreakdownConsultation, tvBreakdownMedicine, tvBreakdownProcedure;
    private ProgressBar pbConsultation, pbMedicine, pbProcedure;
    private TextView tvStatCompleted, tvStatCancelled, tvStatNoShow;
    private Button btnExportReport;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_owner_financial_report);

        initViews();
        loadReportData();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvReportRevenueTotal = findViewById(R.id.tvReportRevenueTotal);
        tvReportDoctorPayout = findViewById(R.id.tvReportDoctorPayout);
        tvReportNetProfit = findViewById(R.id.tvReportNetProfit);

        tvBreakdownConsultation = findViewById(R.id.tvBreakdownConsultation);
        tvBreakdownMedicine = findViewById(R.id.tvBreakdownMedicine);
        tvBreakdownProcedure = findViewById(R.id.tvBreakdownProcedure);

        pbConsultation = findViewById(R.id.pbConsultation);
        pbMedicine = findViewById(R.id.pbMedicine);
        pbProcedure = findViewById(R.id.pbProcedure);

        tvStatCompleted = findViewById(R.id.tvStatCompleted);
        tvStatCancelled = findViewById(R.id.tvStatCancelled);
        tvStatNoShow = findViewById(R.id.tvStatNoShow);
        btnExportReport = findViewById(R.id.btnExportReport);

        ivBack.setOnClickListener(v -> finish());
        btnExportReport.setOnClickListener(v -> downloadReportFileOverTcp());
    }

    private void loadReportData() {
        TcpClient.sendRequest("ADMIN_DASHBOARD_SUMMARY", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                JSONObject data = response.optJSONObject("data");
                if (data == null) return;

                tvStatCompleted.setText(data.optInt("completedAppointments", 0) + " ca");
                tvStatCancelled.setText(data.optInt("cancelledAppointments", 0) + " ca");
                tvStatNoShow.setText(data.optInt("noShowAppointments", 0) + " ca");

                double totalRevenue = data.optDouble("totalRevenue", 0);
                double consultation = data.optDouble("consultationRevenue", totalRevenue * 0.303);
                double medicine = data.optDouble("medicineRevenue", totalRevenue * 0.394);
                double procedure = data.optDouble("procedureRevenue", totalRevenue * 0.303);

                double doctorPayout = consultation * 0.70;
                double netProfit = totalRevenue - doctorPayout;

                tvReportRevenueTotal.setText(DateTimeUtils.formatCurrency(totalRevenue));
                tvReportDoctorPayout.setText(DateTimeUtils.formatCurrency(doctorPayout));
                tvReportNetProfit.setText(DateTimeUtils.formatCurrency(netProfit));

                tvBreakdownConsultation.setText("• Tiền khám bệnh Cơ Xương Khớp: " + DateTimeUtils.formatCurrency(consultation) + " (30.3%)");
                tvBreakdownMedicine.setText("• Tiền thuốc điều trị: " + DateTimeUtils.formatCurrency(medicine) + " (39.4%)");
                tvBreakdownProcedure.setText("• Tiền thủ thuật & trị liệu: " + DateTimeUtils.formatCurrency(procedure) + " (30.3%)");

                pbConsultation.setProgress(30);
                pbMedicine.setProgress(39);
                pbProcedure.setProgress(30);
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(OwnerFinancialReportActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void downloadReportFileOverTcp() {
        btnExportReport.setEnabled(false);
        File exportDir = new File(getFilesDir(), "tcp_downloads");
        TcpClient.downloadFile("DOWNLOAD_REPORT_FILE", new JSONObject(), exportDir, new TcpClient.FileCallback() {
            @Override
            public void onSuccess(File file) {
                if (isFinishing() || isDestroyed()) return;
                btnExportReport.setEnabled(true);
                StringBuilder sb = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line).append('\n');
                } catch (Exception ignored) {}

                new AlertDialog.Builder(OwnerFinancialReportActivity.this)
                        .setTitle("Đã nhận file báo cáo qua TCP")
                        .setMessage("Tên file: " + file.getName() + "\nDung lượng: " + file.length()
                                + " bytes\nLưu tại: " + file.getAbsolutePath() + "\n\n" + sb)
                        .setPositiveButton("Đóng", null)
                        .show();
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                btnExportReport.setEnabled(true);
                Toast.makeText(OwnerFinancialReportActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
