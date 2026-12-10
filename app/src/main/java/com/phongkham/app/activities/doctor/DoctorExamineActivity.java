package com.phongkham.app.activities.doctor;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.adapters.PrescriptionAdapter;
import com.phongkham.app.models.Appointment;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.network.TcpClient;
import com.phongkham.app.models.PrescriptionItem;

import java.util.ArrayList;
import java.util.List;

public class DoctorExamineActivity extends AppCompatActivity {
    private ImageView ivBack;
    private TextView tvExaminePatientName, tvExamineReason, tvExamineMedicalHistory, tvExamineVitals, tvVitalsAlert, tvAddMedicine;
    private EditText etExamineSymptoms, etDifferentialDiagnosis, etExamineDiagnosis, etExamineTests, etExamineNotes, etExamineFollowUpDate;
    private RecyclerView rvExaminePrescription;
    private Button btnCompleteExamine;


    private Appointment appointment;
    private List<PrescriptionItem> prescriptionItems = new ArrayList<>();
    private PrescriptionAdapter prescriptionAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_doctor_examine);


        appointment = (Appointment) getIntent().getSerializableExtra("appointment");

        initViews();
        displayPatientData();
        setupListeners();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvExaminePatientName = findViewById(R.id.tvExaminePatientName);
        tvExamineReason = findViewById(R.id.tvExamineReason);
        tvExamineMedicalHistory = findViewById(R.id.tvExamineMedicalHistory);
        tvExamineVitals = findViewById(R.id.tvExamineVitals);
        tvVitalsAlert = findViewById(R.id.tvVitalsAlert);
        tvAddMedicine = findViewById(R.id.tvAddMedicine);

        etExamineSymptoms = findViewById(R.id.etExamineSymptoms);
        etDifferentialDiagnosis = findViewById(R.id.etDifferentialDiagnosis);
        etExamineDiagnosis = findViewById(R.id.etExamineDiagnosis);
        etExamineTests = findViewById(R.id.etExamineTests);
        etExamineNotes = findViewById(R.id.etExamineNotes);
        etExamineFollowUpDate = findViewById(R.id.etExamineFollowUpDate);
        rvExaminePrescription = findViewById(R.id.rvExaminePrescription);
        btnCompleteExamine = findViewById(R.id.btnCompleteExamine);

        rvExaminePrescription.setLayoutManager(new LinearLayoutManager(this));
        prescriptionAdapter = new PrescriptionAdapter(this, prescriptionItems);
        rvExaminePrescription.setAdapter(prescriptionAdapter);
    }

    private void displayPatientData() {
        if (appointment == null) return;
        tvExaminePatientName.setText("Bá»‡nh nhÃ¢n: " + appointment.getPatientName()
                + " (MÃ£ khÃ¡m: " + appointment.getAppointmentCode() + ")");
        tvExamineReason.setText("LÃ½ do khÃ¡m: " + appointment.getSymptoms());
        etExamineSymptoms.setText(appointment.getSymptoms());
        btnCompleteExamine.setEnabled(false);
        findViewById(R.id.btnReferPatient).setVisibility(View.GONE);
        findViewById(R.id.btnVisitServices).setVisibility(View.GONE);
        tvAddMedicine.setEnabled(false);
        tvVitalsAlert.setVisibility(View.GONE);

        ClinicSocketService.appointmentAction("CLINICAL_GET_CONTEXT", appointment.getId(), null, null,
                new TcpClient.ResponseCallback() {
                    @Override
                    public void onSuccess(org.json.JSONObject response) {
                        org.json.JSONObject context = response.optJSONObject("data");
                        if (context == null || isFinishing()) return;
                        StringBuilder history = new StringBuilder("Tiá»n sá»­: ").append(context.optString("history", "ChÆ°a ghi"))
                                .append("\nDá»‹ á»©ng: ").append(context.optString("allergies", "ChÆ°a ghi"));
                        org.json.JSONArray previous = context.optJSONArray("previous");
                        for (int i = 0; previous != null && i < previous.length(); i++) {
                            org.json.JSONObject row = previous.optJSONObject(i);
                            if (row != null) history.append("\n").append(row.optString("date")).append(" Â· ")
                                    .append(row.optString("diagnosis"));
                        }
                        tvExamineMedicalHistory.setText(history);
                        org.json.JSONObject vitals = context.optJSONObject("vitals");
                        tvExamineVitals.setText(vitals == null ? "ChÆ°a ghi dáº¥u hiá»‡u sinh tá»“n." :
                                "Huyáº¿t Ã¡p: " + vitals.optString("bloodPressure") + " mmHg\nChiá»u cao: "
                                        + vitals.optString("height") + " cm Â· CÃ¢n náº·ng: " + vitals.optString("weight")
                                        + " kg\nNhá»‹p tim: " + vitals.optString("heartRate") + " Â· Nhiá»‡t Ä‘á»™: "
                                        + vitals.optString("temperature") + " Â°C Â· SpOâ‚‚: " + vitals.optString("spo2") + "%");

                        org.json.JSONObject record = context.optJSONObject("record");
                        org.json.JSONArray amendments = context.optJSONArray("amendments");
                        if (amendments != null) for (int i = 0; i < amendments.length(); i++) {
                            org.json.JSONObject update = amendments.optJSONObject(i);
                            tvExamineMedicalHistory.append("\nBá»• sung " + update.optString("createdAt") + ": " + update.optString("content"));
                        }
                        findViewById(R.id.btnAmendRecord).setVisibility(record == null ? View.GONE : View.VISIBLE);
                        if (record == null && !Appointment.STATUS_COMPLETED.equals(appointment.getStatus())) {
                            btnCompleteExamine.setEnabled(true);
                            findViewById(R.id.btnReferPatient).setVisibility(View.VISIBLE);
                            findViewById(R.id.btnVisitServices).setVisibility(View.VISIBLE);
                            tvAddMedicine.setEnabled(true);
                            return;
                        }
                        if (record != null) {
                            etExamineSymptoms.setText(record.optString("symptoms"));
                            etDifferentialDiagnosis.setText(record.optString("differentialDiagnosis"));
                            etExamineDiagnosis.setText(record.optString("diagnosis"));
                            etExamineTests.setText(record.optString("tests"));
                            etExamineNotes.setText(record.optString("notes"));
                            etExamineFollowUpDate.setText(record.optString("followUpDate"));
                            prescriptionItems.addAll(ClinicSocketService.readPrescription(record.optJSONArray("prescription")));
                            prescriptionAdapter.notifyDataSetChanged();
                        }
                        for (EditText field : new EditText[]{etExamineSymptoms, etDifferentialDiagnosis,
                                etExamineDiagnosis, etExamineTests, etExamineNotes, etExamineFollowUpDate}) {
                            field.setEnabled(false);
                        }
                    }

                    @Override public void onError(String message) {
                        Toast.makeText(DoctorExamineActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());
        tvAddMedicine.setOnClickListener(v -> showAddMedicineDialog());
        btnCompleteExamine.setOnClickListener(v -> handleCompleteExamine());
        findViewById(R.id.btnReferPatient).setOnClickListener(v -> referPatient());
        findViewById(R.id.btnAmendRecord).setOnClickListener(v -> amendRecord());
        findViewById(R.id.btnVisitServices).setOnClickListener(v -> showServices());
    }

    private void showAddMedicineDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("KÃª thÃªm thuá»‘c Ä‘iá»u trá»‹");

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_add_medicine, null);
        EditText etMedName = view.findViewById(R.id.etMedName);
        EditText etQuantity = view.findViewById(R.id.etQuantity);
        EditText etUnit = view.findViewById(R.id.etUnit);
        EditText etDosage = view.findViewById(R.id.etDosage);
        EditText etInstruction = view.findViewById(R.id.etInstruction);
        builder.setView(view);

        builder.setPositiveButton("ThÃªm vÃ o Ä‘Æ¡n", (dialog, which) -> {
            String name = etMedName.getText().toString().trim();
            String qtyStr = etQuantity.getText().toString().trim();
            String unit = etUnit.getText().toString().trim();
            String dosage = etDosage.getText().toString().trim();
            String instruction = etInstruction.getText().toString().trim();

            if (name.isEmpty()) {
                Toast.makeText(DoctorExamineActivity.this, "Vui lÃ²ng nháº­p tÃªn thuá»‘c!", Toast.LENGTH_SHORT).show();
                return;
            }

            int qty = 1;
            try {
                qty = Integer.parseInt(qtyStr);
            } catch (Exception ignored) {}

            prescriptionItems.add(new PrescriptionItem(name, qty, unit.isEmpty() ? "viÃªn" : unit, dosage, instruction));
            prescriptionAdapter.notifyDataSetChanged();
        });

        builder.setNegativeButton("Há»§y", null);
        builder.show();
    }

    private void showServices() {
        ClinicSocketService.appointmentAction("CLINICAL_GET_CONTEXT", appointment.getId(), null, null,
                new TcpClient.ResponseCallback() {
                    @Override public void onSuccess(org.json.JSONObject response) {
                        org.json.JSONObject context = response.optJSONObject("data");
                        org.json.JSONArray orders = context == null ? null : context.optJSONArray("serviceOrders");
                        java.util.List<String> labels = new java.util.ArrayList<>();
                        int count = orders == null ? 0 : orders.length();
                        for (int i = 0; i < count; i++) {
                            org.json.JSONObject order = orders.optJSONObject(i);
                            labels.add(order.optString("name") + ("ORDERED".equals(order.optString("status"))
                                    ? " Â· Chá» thá»±c hiá»‡n" : " Â· ÄÃ£ thá»±c hiá»‡n"));
                        }
                        labels.add("ThÃªm chá»‰ Ä‘á»‹nh");
                        new AlertDialog.Builder(DoctorExamineActivity.this).setTitle("Dá»‹ch vá»¥ cá»§a láº§n khÃ¡m")
                                .setItems(labels.toArray(new String[0]), (dialog, index) -> {
                                    if (index == count) selectService();
                                    else if ("ORDERED".equals(orders.optJSONObject(index).optString("status"))) {
                                        org.json.JSONObject order = orders.optJSONObject(index);
                                        new AlertDialog.Builder(DoctorExamineActivity.this).setTitle(order.optString("name"))
                                                .setItems(new String[]{"Ghi káº¿t quáº£", "Há»§y chá»‰ Ä‘á»‹nh"}, (choice, indexAction) -> {
                                                    if (indexAction == 0) captureServiceResult(order);
                                                    else requestCancelService(order);
                                                }).setNegativeButton("ÄÃ³ng", null).show();
                                    }
                                }).setNegativeButton("ÄÃ³ng", null).show();
                    }

                    @Override public void onError(String message) {
                        Toast.makeText(DoctorExamineActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void selectService() {
        ClinicSocketService.appointmentAction("SERVICE_LIST", appointment.getId(), null, null, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(org.json.JSONObject response) {
                org.json.JSONArray catalog = response.optJSONArray("data");
                if (catalog == null || catalog.length() == 0) return;
                String[] labels = new String[catalog.length()];
                for (int i = 0; i < labels.length; i++) labels[i] = catalog.optJSONObject(i).optString("name");
                new AlertDialog.Builder(DoctorExamineActivity.this).setTitle("Chá»‰ Ä‘á»‹nh dá»‹ch vá»¥")
                        .setItems(labels, (dialog, index) ->
                                orderService(catalog.optJSONObject(index)))
                        .setNegativeButton("Quay láº¡i", null).show();
            }

            @Override public void onError(String message) {
                Toast.makeText(DoctorExamineActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void amendRecord() {
        android.widget.LinearLayout fields = new android.widget.LinearLayout(this);
        fields.setOrientation(android.widget.LinearLayout.VERTICAL);
        EditText reason = new EditText(this);
        reason.setHint("LÃ½ do bá»• sung");
        EditText content = new EditText(this);
        content.setHint("Ná»™i dung bá»• sung");
        fields.addView(reason);
        fields.addView(content);
        new AlertDialog.Builder(this).setTitle("Bá»• sung há»“ sÆ¡ Ä‘Ã£ khÃ³a").setView(fields)
                .setPositiveButton("Ghi bá»• sung", (dialog, which) -> {
                    org.json.JSONObject data = new org.json.JSONObject();
                    try {
                        data.put("appointmentId", appointment.getId());
                        data.put("reason", reason.getText().toString());
                        data.put("content", content.getText().toString());
                    } catch (org.json.JSONException e) {
                        return;
                    }
                    TcpClient.sendRequest("MEDICAL_RECORD_AMEND", data, new TcpClient.ResponseCallback() {
                        @Override public void onSuccess(org.json.JSONObject response) { displayPatientData(); }
                        @Override public void onError(String message) {
                            Toast.makeText(DoctorExamineActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
                }).setNegativeButton("Quay láº¡i", null).show();
    }

    private void captureServiceResult(org.json.JSONObject order) {
        showServiceFields(order.optString("name"), "Káº¿t quáº£ thá»±c hiá»‡n", "CÆ¡ sá»Ÿ ngoÃ i, náº¿u cÃ³",
                order.optString("externalProvider"), (result, provider) ->
                        submitService("SERVICE_ORDER_COMPLETE", "orderId", order.optInt("id"), "resultText", result, provider));
    }

    private void orderService(org.json.JSONObject service) {
        showServiceFields("Chá»‰ Ä‘á»‹nh " + service.optString("name"), "LÃ½ do lÃ¢m sÃ ng",
                service.optBoolean("inHouse") ? "CÆ¡ sá»Ÿ ngoÃ i, náº¿u cÃ³" : "NÆ¡i thá»±c hiá»‡n bÃªn ngoÃ i", "",
                (reason, provider) -> submitService("SERVICE_ORDER_CREATE", "serviceId", service.optInt("id"),
                        "reason", reason, provider));
    }

    private void requestCancelService(org.json.JSONObject order) {
        EditText reason = new EditText(this);
        reason.setHint("LÃ½ do há»§y");
        new AlertDialog.Builder(this).setTitle("Há»§y chá»‰ Ä‘á»‹nh").setView(reason)
                .setPositiveButton("Há»§y chá»‰ Ä‘á»‹nh", (dialog, which) ->
                        submitService("SERVICE_ORDER_CANCEL", "orderId", order.optInt("id"),
                                "reason", reason.getText().toString(), ""))
                .setNegativeButton("Quay láº¡i", null).show();
    }

    private void showServiceFields(String title, String detailHint, String providerHint, String providerName,
                                   java.util.function.BiConsumer<String, String> submit) {
        android.widget.LinearLayout fields = new android.widget.LinearLayout(this);
        fields.setOrientation(android.widget.LinearLayout.VERTICAL);
        EditText detail = new EditText(this);
        detail.setHint(detailHint);
        EditText provider = new EditText(this);
        provider.setHint(providerHint);
        provider.setText(providerName);
        fields.addView(detail);
        fields.addView(provider);
        new AlertDialog.Builder(this).setTitle(title).setView(fields)
                .setPositiveButton("LÆ°u", (dialog, which) -> submit.accept(detail.getText().toString(), provider.getText().toString()))
                .setNegativeButton("ÄÃ³ng", null).show();
    }

    private void submitService(String action, String idField, int id, String detailField, String detail, String provider) {
        org.json.JSONObject data = new org.json.JSONObject();
        try {
            data.put("appointmentId", appointment.getId());
            data.put(idField, id);
            data.put(detailField, detail);
            data.put("externalProvider", provider);
        } catch (org.json.JSONException e) {
            return;
        }
        TcpClient.sendRequest(action, data, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(org.json.JSONObject response) { showServices(); }
            @Override public void onError(String message) {
                Toast.makeText(DoctorExamineActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void referPatient() {
        if (appointment == null) return;
        android.widget.LinearLayout form = new android.widget.LinearLayout(this);
        form.setOrientation(android.widget.LinearLayout.VERTICAL);
        EditText destination = new EditText(this);
        destination.setHint("Bá»‡nh viá»‡n hoáº·c cÆ¡ sá»Ÿ tiáº¿p nháº­n");
        EditText reason = new EditText(this);
        reason.setHint("LÃ½ do chuyá»ƒn viá»‡n");
        android.widget.Spinner urgency = new android.widget.Spinner(this);
        urgency.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"VÆ°á»£t kháº£ nÄƒng thá»±c hiá»‡n", "Kháº©n cáº¥p"}));
        form.addView(destination);
        form.addView(reason);
        form.addView(urgency);
        new AlertDialog.Builder(this).setTitle("Láº­p phiáº¿u chuyá»ƒn viá»‡n").setView(form)
                .setPositiveButton("XÃ¡c nháº­n", (dialog, which) -> {
                    org.json.JSONObject data = new org.json.JSONObject();
                    try {
                        data.put("appointmentId", appointment.getId());
                        data.put("destination", destination.getText().toString());
                        data.put("reason", reason.getText().toString());
                        data.put("urgency", urgency.getSelectedItemPosition() == 1 ? "URGENT" : "OUTSIDE_CAPACITY");
                    } catch (org.json.JSONException e) {
                        Toast.makeText(this, "KhÃ´ng thá»ƒ gá»­i phiáº¿u chuyá»ƒn viá»‡n.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    TcpClient.sendRequest("REFERRAL_CREATE", data, new TcpClient.ResponseCallback() {
                        @Override public void onSuccess(org.json.JSONObject response) {
                            Toast.makeText(DoctorExamineActivity.this, "ÄÃ£ láº­p phiáº¿u chuyá»ƒn viá»‡n.", Toast.LENGTH_LONG).show();
                            finish();
                        }
                        @Override public void onError(String message) {
                            Toast.makeText(DoctorExamineActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
                }).setNegativeButton("Há»§y", null).show();
    }

    private void handleCompleteExamine() {
        if (appointment == null) return;

        String diagnosis = etExamineDiagnosis.getText().toString().trim();
        if (diagnosis.isEmpty()) {
            Toast.makeText(this, "Vui lÃ²ng nháº­p cháº©n Ä‘oÃ¡n xÃ¡c Ä‘á»‹nh cho bá»‡nh nhÃ¢n!", Toast.LENGTH_SHORT).show();
            return;
        }

        org.json.JSONObject record = new org.json.JSONObject();
        try {
            record.put("appointmentId", appointment.getId());
            record.put("symptoms", etExamineSymptoms.getText().toString().trim());
            record.put("differentialDiagnosis", etDifferentialDiagnosis.getText().toString().trim());
            record.put("diagnosis", diagnosis);
            record.put("tests", etExamineTests.getText().toString().trim());
            record.put("notes", etExamineNotes.getText().toString().trim());
            record.put("followUpDate", etExamineFollowUpDate.getText().toString().trim());

            org.json.JSONArray prescription = new org.json.JSONArray();
            for (PrescriptionItem item : prescriptionItems) {
                org.json.JSONObject line = new org.json.JSONObject();
                line.put("name", item.getMedicineName());
                line.put("quantity", item.getQuantity());
                line.put("unit", item.getUnit());
                line.put("dosage", item.getDosage());
                line.put("instructions", item.getInstructions());
                prescription.put(line);
            }
            record.put("prescription", prescription);
        } catch (org.json.JSONException e) {
            Toast.makeText(this, "KhÃ´ng thá»ƒ gá»­i há»“ sÆ¡ khÃ¡m.", Toast.LENGTH_SHORT).show();
            return;
        }

        btnCompleteExamine.setEnabled(false);
        TcpClient.sendRequest("MEDICAL_RECORD_FINALIZE", record, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(org.json.JSONObject response) {
                Toast.makeText(DoctorExamineActivity.this, "ÄÃ£ lÆ°u káº¿t luáº­n khÃ¡m.", Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override public void onError(String message) {
                btnCompleteExamine.setEnabled(true);
                Toast.makeText(DoctorExamineActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
