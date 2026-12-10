package com.phongkham.app.activities.owner;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.network.TcpClient;
import com.phongkham.app.utils.DateTimeUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class OwnerDoctorIncomeActivity extends AppCompatActivity {
    private ImageView ivBack;
    private TextView tvTotalDoctorPayout, tvTotalClinicRetained;
    private RecyclerView rvDoctorIncome;

    private final List<JSONObject> doctorRows = new ArrayList<>();
    private DoctorIncomeAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_owner_doctor_income);

        initViews();
        loadDoctorIncomeData();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTotalDoctorPayout = findViewById(R.id.tvTotalDoctorPayout);
        tvTotalClinicRetained = findViewById(R.id.tvTotalClinicRetained);
        rvDoctorIncome = findViewById(R.id.rvDoctorIncome);

        ivBack.setOnClickListener(v -> finish());
        rvDoctorIncome.setLayoutManager(new LinearLayoutManager(this));
    }

    private void loadDoctorIncomeData() {
        TcpClient.sendRequest("OWNER_DOCTOR_INCOME_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                tvTotalDoctorPayout.setText(DateTimeUtils.formatCurrency(response.optDouble("totalPayout", 0)));
                tvTotalClinicRetained.setText(DateTimeUtils.formatCurrency(response.optDouble("totalRetained", 0)));

                doctorRows.clear();
                JSONArray rows = response.optJSONArray("data");
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject row = rows.optJSONObject(i);
                    if (row != null) doctorRows.add(row);
                }
                adapter = new DoctorIncomeAdapter();
                rvDoctorIncome.setAdapter(adapter);
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(OwnerDoctorIncomeActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    class DoctorIncomeAdapter extends RecyclerView.Adapter<DoctorIncomeAdapter.ViewHolder> {
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_owner_doctor_income, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            JSONObject doc = doctorRows.get(position);
            int docId = doc.optInt("id");
            String fullName = doc.optString("fullName");
            String degree = doc.optString("degree");
            String specialty = doc.optString("specialtyName");
            int rate = doc.optInt("commissionRate", 70);
            int count = doc.optInt("appointmentCount", 0);
            double rev = doc.optDouble("revenue", 0);
            double takeHome = doc.optDouble("payout", 0);

            holder.tvDoctorItemName.setText((degree.isEmpty() ? "" : degree + " ") + fullName);
            holder.tvDoctorItemSpecialty.setText("Chuyên khoa " + specialty);
            holder.tvDoctorCommissionRate.setText("Hoa hồng: " + rate + "%");
            holder.tvDoctorTotalAppointments.setText(count + " ca");
            holder.tvDoctorGeneratedRevenue.setText(DateTimeUtils.formatCurrency(rev));
            holder.tvDoctorTakeHomePay.setText(DateTimeUtils.formatCurrency(takeHome));

            holder.btnAdjustCommission.setOnClickListener(v -> showAdjustRateDialog(docId, fullName, rate));
            holder.btnPayoutDoctor.setOnClickListener(v -> showPayoutConfirmDialog(docId, fullName, takeHome));
        }

        @Override
        public int getItemCount() {
            return doctorRows.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvDoctorItemName, tvDoctorItemSpecialty, tvDoctorCommissionRate;
            TextView tvDoctorTotalAppointments, tvDoctorGeneratedRevenue, tvDoctorTakeHomePay;
            Button btnAdjustCommission, btnPayoutDoctor;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvDoctorItemName = itemView.findViewById(R.id.tvDoctorItemName);
                tvDoctorItemSpecialty = itemView.findViewById(R.id.tvDoctorItemSpecialty);
                tvDoctorCommissionRate = itemView.findViewById(R.id.tvDoctorCommissionRate);
                tvDoctorTotalAppointments = itemView.findViewById(R.id.tvDoctorTotalAppointments);
                tvDoctorGeneratedRevenue = itemView.findViewById(R.id.tvDoctorGeneratedRevenue);
                tvDoctorTakeHomePay = itemView.findViewById(R.id.tvDoctorTakeHomePay);
                btnAdjustCommission = itemView.findViewById(R.id.btnAdjustCommission);
                btnPayoutDoctor = itemView.findViewById(R.id.btnPayoutDoctor);
            }
        }
    }

    private void showAdjustRateDialog(int docId, String fullName, int currentRate) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Tùy chỉnh tỷ lệ hoa hồng");

        final EditText etRate = new EditText(this);
        etRate.setHint("Nhập tỷ lệ % bác sĩ nhận (0 - 100)");
        etRate.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etRate.setText(String.valueOf(currentRate));
        builder.setView(etRate);

        builder.setPositiveButton("Cập nhật", (dialog, which) -> {
            try {
                int newRate = Integer.parseInt(etRate.getText().toString().trim());
                JSONObject data = new JSONObject();
                data.put("doctorId", docId);
                data.put("rate", newRate);
                TcpClient.sendRequest("DOCTOR_COMMISSION_SET", data, new TcpClient.ResponseCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        if (isFinishing() || isDestroyed()) return;
                        Toast.makeText(OwnerDoctorIncomeActivity.this,
                                "Đã cập nhật tỷ lệ " + newRate + "% cho bác sĩ " + fullName, Toast.LENGTH_SHORT).show();
                        loadDoctorIncomeData();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isFinishing() && !isDestroyed()) {
                            Toast.makeText(OwnerDoctorIncomeActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            } catch (Exception e) {
                Toast.makeText(this, "Giá trị không hợp lệ!", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    private void showPayoutConfirmDialog(int docId, String fullName, double amount) {
        new AlertDialog.Builder(this)
                .setTitle("Xác nhận chi trả thu nhập")
                .setMessage("Chủ phòng khám xác nhận thanh toán số tiền: " + DateTimeUtils.formatCurrency(amount)
                        + "\ncho " + fullName + "?")
                .setPositiveButton("Xác nhận chi trả", (dialog, which) -> {
                    JSONObject data = new JSONObject();
                    try {
                        data.put("doctorId", docId);
                        data.put("amount", amount);
                    } catch (JSONException ignored) {}
                    TcpClient.sendRequest("DOCTOR_PAYOUT_LOG", data, new TcpClient.ResponseCallback() {
                        @Override
                        public void onSuccess(JSONObject response) {
                            if (!isFinishing() && !isDestroyed()) {
                                Toast.makeText(OwnerDoctorIncomeActivity.this,
                                        "Đã ghi nhận chi trả " + DateTimeUtils.formatCurrency(amount) + " cho " + fullName + "!", Toast.LENGTH_LONG).show();
                            }
                        }

                        @Override
                        public void onError(String message) {
                            if (!isFinishing() && !isDestroyed()) {
                                Toast.makeText(OwnerDoctorIncomeActivity.this, message, Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
