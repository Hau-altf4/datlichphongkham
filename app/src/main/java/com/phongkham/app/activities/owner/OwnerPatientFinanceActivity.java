package com.phongkham.app.activities.owner;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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
import com.phongkham.app.models.Invoice;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.network.TcpClient;
import com.phongkham.app.utils.DateTimeUtils;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class OwnerPatientFinanceActivity extends AppCompatActivity {
    private ImageView ivBack;
    private EditText etPatientFinanceSearch;
    private Button btnFilterAll, btnFilterPaid, btnFilterUnpaid;
    private TextView tvTotalCollected, tvTotalUnpaidDebt;
    private RecyclerView rvPatientFinance;

    private List<Invoice> allInvoices = new ArrayList<>();
    private final List<Invoice> displayInvoices = new ArrayList<>();
    private int currentFilter = 0; // 0: All, 1: Paid, 2: Unpaid
    private PatientFinanceAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_owner_patient_finance);

        initViews();
        loadInvoices();
        setupSearchAndFilters();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        etPatientFinanceSearch = findViewById(R.id.etPatientFinanceSearch);
        btnFilterAll = findViewById(R.id.btnFilterAll);
        btnFilterPaid = findViewById(R.id.btnFilterPaid);
        btnFilterUnpaid = findViewById(R.id.btnFilterUnpaid);
        tvTotalCollected = findViewById(R.id.tvTotalCollected);
        tvTotalUnpaidDebt = findViewById(R.id.tvTotalUnpaidDebt);
        rvPatientFinance = findViewById(R.id.rvPatientFinance);

        ivBack.setOnClickListener(v -> finish());
        rvPatientFinance.setLayoutManager(new LinearLayoutManager(this));
    }

    private void loadInvoices() {
        TcpClient.sendRequest("OWNER_INVOICE_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                allInvoices = ClinicSocketService.readInvoices(response.optJSONArray("data"));
                tvTotalCollected.setText(DateTimeUtils.formatCurrency(response.optDouble("collected", 0)));
                tvTotalUnpaidDebt.setText(DateTimeUtils.formatCurrency(response.optDouble("unpaid", 0)));
                applyFilterAndSearch();
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(OwnerPatientFinanceActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void setupSearchAndFilters() {
        btnFilterAll.setOnClickListener(v -> {
            currentFilter = 0;
            updateFilterButtonStyles();
            applyFilterAndSearch();
        });
        btnFilterPaid.setOnClickListener(v -> {
            currentFilter = 1;
            updateFilterButtonStyles();
            applyFilterAndSearch();
        });
        btnFilterUnpaid.setOnClickListener(v -> {
            currentFilter = 2;
            updateFilterButtonStyles();
            applyFilterAndSearch();
        });
        etPatientFinanceSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applyFilterAndSearch(); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void updateFilterButtonStyles() {
        btnFilterAll.setBackgroundTintList(android.content.res.ColorStateList.valueOf(currentFilter == 0 ? 0xFF0284C7 : 0xFFF1F5F9));
        btnFilterAll.setTextColor(currentFilter == 0 ? 0xFFFFFFFF : 0xFF334155);

        btnFilterPaid.setBackgroundTintList(android.content.res.ColorStateList.valueOf(currentFilter == 1 ? 0xFF0284C7 : 0xFFF1F5F9));
        btnFilterPaid.setTextColor(currentFilter == 1 ? 0xFFFFFFFF : 0xFF334155);

        btnFilterUnpaid.setBackgroundTintList(android.content.res.ColorStateList.valueOf(currentFilter == 2 ? 0xFF0284C7 : 0xFFF1F5F9));
        btnFilterUnpaid.setTextColor(currentFilter == 2 ? 0xFFFFFFFF : 0xFF334155);
    }

    private void applyFilterAndSearch() {
        String query = etPatientFinanceSearch.getText().toString().trim().toLowerCase();
        displayInvoices.clear();

        for (Invoice inv : allInvoices) {
            boolean matchesFilter = true;
            if (currentFilter == 1) {
                matchesFilter = Invoice.STATUS_PAID.equals(inv.getStatus());
            } else if (currentFilter == 2) {
                matchesFilter = !Invoice.STATUS_PAID.equals(inv.getStatus());
            }

            boolean matchesSearch = query.isEmpty()
                    || (inv.getPatientName() != null && inv.getPatientName().toLowerCase().contains(query))
                    || (inv.getAppointmentCode() != null && inv.getAppointmentCode().toLowerCase().contains(query));

            if (matchesFilter && matchesSearch) {
                displayInvoices.add(inv);
            }
        }

        adapter = new PatientFinanceAdapter();
        rvPatientFinance.setAdapter(adapter);
    }

    class PatientFinanceAdapter extends RecyclerView.Adapter<PatientFinanceAdapter.ViewHolder> {
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_owner_patient_finance, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Invoice inv = displayInvoices.get(position);
            holder.tvPatientItemName.setText(inv.getPatientName() != null ? inv.getPatientName() : "Bệnh nhân");
            holder.tvPatientItemPhone.setText("Mã phiếu: " + inv.getAppointmentCode() + " • Ngày: "
                    + (inv.getCreatedAt() != null && !inv.getCreatedAt().isEmpty() ? inv.getCreatedAt() : "Hôm nay"));

            holder.tvFeeConsultation.setText("Khám: " + DateTimeUtils.formatCurrency(inv.getConsultationFee()));
            holder.tvFeeMedicine.setText("Thuốc: " + DateTimeUtils.formatCurrency(inv.getMedicineFee()));
            holder.tvFeeProcedure.setText("Thủ thuật: " + DateTimeUtils.formatCurrency(inv.getTestFee()));
            holder.tvInvoiceTotalAmount.setText(DateTimeUtils.formatCurrency(inv.getTotalAmount()));

            boolean isPaid = Invoice.STATUS_PAID.equals(inv.getStatus());
            if (isPaid) {
                holder.tvInvoiceStatusBadge.setText("ĐÃ THANH TOÁN");
                holder.tvInvoiceStatusBadge.setBackgroundColor(0xFFDCFCE7);
                holder.tvInvoiceStatusBadge.setTextColor(0xFF16A34A);
                holder.btnCollectMoney.setVisibility(View.GONE);
            } else {
                holder.tvInvoiceStatusBadge.setText("CHƯA THANH TOÁN (CÔNG NỢ)");
                holder.tvInvoiceStatusBadge.setBackgroundColor(0xFFFEE2E2);
                holder.tvInvoiceStatusBadge.setTextColor(0xFFDC2626);
                holder.btnCollectMoney.setVisibility(View.VISIBLE);
                holder.btnCollectMoney.setOnClickListener(v -> showCollectMoneyDialog(inv));
            }
        }

        @Override
        public int getItemCount() {
            return displayInvoices.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvPatientItemName, tvPatientItemPhone, tvInvoiceStatusBadge;
            TextView tvFeeConsultation, tvFeeMedicine, tvFeeProcedure, tvInvoiceTotalAmount;
            Button btnCollectMoney;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvPatientItemName = itemView.findViewById(R.id.tvPatientItemName);
                tvPatientItemPhone = itemView.findViewById(R.id.tvPatientItemPhone);
                tvInvoiceStatusBadge = itemView.findViewById(R.id.tvInvoiceStatusBadge);
                tvFeeConsultation = itemView.findViewById(R.id.tvFeeConsultation);
                tvFeeMedicine = itemView.findViewById(R.id.tvFeeMedicine);
                tvFeeProcedure = itemView.findViewById(R.id.tvFeeProcedure);
                tvInvoiceTotalAmount = itemView.findViewById(R.id.tvInvoiceTotalAmount);
                btnCollectMoney = itemView.findViewById(R.id.btnCollectMoney);
            }
        }
    }

    private void showCollectMoneyDialog(Invoice inv) {
        new AlertDialog.Builder(this)
                .setTitle("Thu tiền viện phí")
                .setMessage("Xác nhận đã thu đủ số tiền: " + DateTimeUtils.formatCurrency(inv.getTotalAmount())
                        + "\ntừ bệnh nhân " + inv.getPatientName() + "?")
                .setPositiveButton("Xác nhận đã thu", (dialog, which) -> {
                    JSONObject data = new JSONObject();
                    try { data.put("appointmentId", inv.getAppointmentId()); } catch (JSONException ignored) {}
                    TcpClient.sendRequest("OWNER_INVOICE_COLLECT", data, new TcpClient.ResponseCallback() {
                        @Override
                        public void onSuccess(JSONObject response) {
                            if (isFinishing() || isDestroyed()) return;
                            Toast.makeText(OwnerPatientFinanceActivity.this, "Đã thu tiền thành công!", Toast.LENGTH_SHORT).show();
                            loadInvoices();
                        }

                        @Override
                        public void onError(String message) {
                            if (!isFinishing() && !isDestroyed()) {
                                Toast.makeText(OwnerPatientFinanceActivity.this, message, Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
