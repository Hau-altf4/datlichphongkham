package com.phongkham.app.activities.patient;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.adapters.TimeSlotAdapter;
import com.phongkham.app.models.Doctor;
import com.phongkham.app.models.Appointment;
import com.phongkham.app.models.Specialty;
import com.phongkham.app.models.TimeSlot;
import com.phongkham.app.network.TcpClient;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.utils.DateTimeUtils;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class BookAppointmentActivity extends AppCompatActivity {

    private ImageView ivBack;
    private Spinner spinnerSpecialty, spinnerDoctor;
    private TextView tvDoctorSummary, tvDoctorWorkingDays;
    private EditText etSelectDate, etSymptoms;
    private RecyclerView rvTimeSlots;
    private Button btnConfirmBooking;

    private android.widget.RadioGroup rgAppointmentType;
    private android.widget.RadioButton rbFirstVisit, rbFollowUp;
    private android.widget.LinearLayout layoutFollowUpDetails;
    private Spinner spinnerOldRecords;
    private TextView tvOldRecordSummary;

    private List<Specialty> specialtyList = new ArrayList<>();
    private List<Doctor> doctorList = new ArrayList<>();
    private int doctorQuery;
    private int slotQuery;
    private TimeSlotAdapter slotAdapter;

    private Doctor currentSelectedDoctor = null;
    private String selectedDate = "";
    private int preSelectedDoctorId = -1;
    private Appointment rescheduleAppointment;
    private int staffPlanId;
    private int staffPatientId;
    private int selectedPlanId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_book_appointment);


        preSelectedDoctorId = getIntent().getIntExtra("selectedDoctorId", -1);

        rescheduleAppointment = (Appointment) getIntent().getSerializableExtra("rescheduleAppointment");
        staffPlanId = getIntent().getIntExtra("followUpPlanId", 0);
        staffPatientId = getIntent().getIntExtra("followUpPatientId", 0);
        initViews();
        if (staffPlanId > 0) {
            rgAppointmentType.setVisibility(View.GONE);
            btnConfirmBooking.setText("Äáº·t lá»‹ch tÃ¡i khÃ¡m");
        }
        if (rescheduleAppointment != null) {
            etSymptoms.setHint("LÃ½ do Ä‘á»•i lá»‹ch");
            btnConfirmBooking.setText("XÃ¡c nháº­n Ä‘á»•i lá»‹ch");
            rgAppointmentType.setVisibility(View.GONE);
        }
        setupSpecialties();
        setupDatePicker();
        setupFollowUpModule();
        setupListeners();
    }

    private Spinner spinnerClinicService;
    private List<JSONObject> consultationServices = new ArrayList<>();

    private void initViews() {
        spinnerClinicService = findViewById(R.id.spinnerClinicService);
        ivBack = findViewById(R.id.ivBack);
        spinnerSpecialty = findViewById(R.id.spinnerSpecialty);
        spinnerDoctor = findViewById(R.id.spinnerDoctor);
        tvDoctorSummary = findViewById(R.id.tvDoctorSummary);
        tvDoctorWorkingDays = findViewById(R.id.tvDoctorWorkingDays);
        etSelectDate = findViewById(R.id.etSelectDate);
        etSymptoms = findViewById(R.id.etSymptoms);
        rvTimeSlots = findViewById(R.id.rvTimeSlots);
        btnConfirmBooking = findViewById(R.id.btnConfirmBooking);

        rgAppointmentType = findViewById(R.id.rgAppointmentType);
        rbFirstVisit = findViewById(R.id.rbFirstVisit);
        rbFollowUp = findViewById(R.id.rbFollowUp);
        layoutFollowUpDetails = findViewById(R.id.layoutFollowUpDetails);
        spinnerOldRecords = findViewById(R.id.spinnerOldRecords);
        tvOldRecordSummary = findViewById(R.id.tvOldRecordSummary);

        selectedDate = DateTimeUtils.getToday();
        etSelectDate.setText(selectedDate);

        rvTimeSlots.setLayoutManager(new GridLayoutManager(this, 2));
    }

    private void setupSpecialties() {
        TcpClient.sendRequest("GET_SPECIALTIES", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                org.json.JSONArray rows = response.optJSONArray("data");
                specialtyList = new ArrayList<>();
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject row = rows.optJSONObject(i);
                    specialtyList.add(new Specialty(row.optInt("id"), row.optString("name"),
                            row.optString("description"), ""));
                }
                showSpecialtyOptions();
            }

            @Override public void onError(String message) { showNetworkMessage(message); }
        });
    }

    private void showSpecialtyOptions() {
        List<String> specialtyNames = new ArrayList<>();
        specialtyNames.add("--- Táº¥t cáº£ dá»‹ch vá»¥ CÆ¡ XÆ°Æ¡ng Khá»›p ---");
        for (Specialty s : specialtyList) {
            specialtyNames.add(s.getName());
        }

        ArrayAdapter<String> specAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, specialtyNames);
        spinnerSpecialty.setAdapter(specAdapter);

        spinnerSpecialty.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 0) {
                    loadDoctors(null);
                } else {
                    Specialty selectedSpec = specialtyList.get(position - 1);
                    loadDoctors(selectedSpec.getId());
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void loadDoctors(Integer specialtyId) {
        int selection = ++doctorQuery;
        currentSelectedDoctor = null;
        loadTimeSlots();
        JSONObject filter = new JSONObject();
        try {
            filter.put("specialtyId", specialtyId == null ? 0 : specialtyId);
        } catch (org.json.JSONException e) {
            showNetworkMessage("KhÃ´ng thá»ƒ gá»­i bá»™ lá»c chuyÃªn khoa.");
            return;
        }
        TcpClient.sendRequest("GET_DOCTORS", filter, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (selection != doctorQuery || isFinishing()) return;
                org.json.JSONArray rows = response.optJSONArray("data");
                doctorList = new ArrayList<>();
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject row = rows.optJSONObject(i);
                    Doctor doctor = new Doctor(row.optInt("id"), row.optInt("userId"), row.optString("fullName"),
                            row.optInt("specialtyId"), row.optString("specialtyName"), row.optString("degree"),
                            row.optInt("experienceYears"), row.optDouble("consultationFee"),
                            (float) row.optDouble("rating"), row.optString("bio"));
                    doctor.setWorkingDays(row.optString("workingDays"));
                    doctorList.add(doctor);
                }
                showDoctorOptions();
            }

            @Override public void onError(String message) {
                if (selection == doctorQuery) showNetworkMessage(message);
            }
        });
    }

    private void showDoctorOptions() {
        List<String> doctorNames = new ArrayList<>();
        int selectIdx = 0;

        for (int i = 0; i < doctorList.size(); i++) {
            Doctor doc = doctorList.get(i);
            doctorNames.add(doc.getFullName() + " (" + doc.getSpecialtyName() + ")");
            if (doc.getId() == preSelectedDoctorId) {
                selectIdx = i;
            }
        }

        if (doctorNames.isEmpty()) {
            doctorNames.add("KhÃ´ng tÃ¬m tháº¥y bÃ¡c sÄ©");
        }

        ArrayAdapter<String> docAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, doctorNames);
        spinnerDoctor.setAdapter(docAdapter);
        if (!doctorList.isEmpty()) {
            spinnerDoctor.setSelection(selectIdx);
        }

        spinnerDoctor.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position < doctorList.size()) {
                    currentSelectedDoctor = doctorList.get(position);
                    loadConsultationServices(currentSelectedDoctor);
                    updateDoctorInfoCard();
                    loadTimeSlots();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void updateDoctorInfoCard() {
        if (currentSelectedDoctor != null) {
            tvDoctorSummary.setText("BÃ¡c sÄ©: " + currentSelectedDoctor.getFullName() + " â€¢ PhÃ­ khÃ¡m: " + DateTimeUtils.formatCurrency(currentSelectedDoctor.getConsultationFee()));
            tvDoctorWorkingDays.setText("Lá»‹ch trá»±c: " + currentSelectedDoctor.getWorkingDays() + " â€¢ " + currentSelectedDoctor.getBio());
        }
    }

    private void setupFollowUpModule() {
        rgAppointmentType.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbFollowUp) {
                layoutFollowUpDetails.setVisibility(View.VISIBLE);
                loadPatientOldRecords();
            } else {
                layoutFollowUpDetails.setVisibility(View.GONE);
                selectedPlanId = 0;
                tvOldRecordSummary.setVisibility(View.GONE);
            }
        });
    }

    private void loadPatientOldRecords() {
        TcpClient.sendRequest("FOLLOW_UP_LIST", null, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                if (!rbFollowUp.isChecked() || isFinishing()) return;
                org.json.JSONArray rows = response.optJSONArray("data");
                List<JSONObject> plans = new ArrayList<>();
                List<String> labels = new ArrayList<>();
                labels.add("Chá»n káº¿ hoáº¡ch tÃ¡i khÃ¡m");
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject plan = rows.optJSONObject(i);
                    if (plan == null || "BOOKED".equals(plan.optString("status"))) continue;
                    plans.add(plan);
                    labels.add("Háº¹n tÃ¡i khÃ¡m ngÃ y " + plan.optString("dueDate"));
                }
                tvOldRecordSummary.setVisibility(View.VISIBLE);
                tvOldRecordSummary.setText(plans.isEmpty() ? "ChÆ°a cÃ³ káº¿ hoáº¡ch tÃ¡i khÃ¡m Ä‘ang chá» Ä‘áº·t lá»‹ch."
                        : "Chá»n káº¿ hoáº¡ch do bÃ¡c sÄ© chá»‰ Ä‘á»‹nh.");
                spinnerOldRecords.setAdapter(new ArrayAdapter<>(BookAppointmentActivity.this,
                        android.R.layout.simple_spinner_dropdown_item, labels));
                spinnerOldRecords.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                    @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                        selectedPlanId = position == 0 ? 0 : plans.get(position - 1).optInt("id");
                    }
                    @Override public void onNothingSelected(AdapterView<?> parent) { selectedPlanId = 0; }
                });
            }
            @Override public void onError(String message) { showNetworkMessage(message); }
        });
    }

    private void setupDatePicker() {
        etSelectDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            int year = c.get(Calendar.YEAR);
            int month = c.get(Calendar.MONTH);
            int day = c.get(Calendar.DAY_OF_MONTH);

            DatePickerDialog dialog = new DatePickerDialog(this, (view, y, m, d) -> {
                Calendar selectedCal = Calendar.getInstance();
                selectedCal.set(y, m, d);
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                selectedDate = sdf.format(selectedCal.getTime());
                etSelectDate.setText(selectedDate);
                loadTimeSlots();
            }, year, month, day);

            dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
            dialog.show();
        });
    }

    private void loadConsultationServices(Doctor selected) {
        consultationServices.clear();
        spinnerClinicService.setAdapter(null);
        ClinicSocketService.consultationServices(selected.getSpecialtyId(), new ClinicSocketService.CatalogCallback<JSONObject>() {
            @Override public void onLoaded(List<JSONObject> entries) {
                if (isFinishing() || currentSelectedDoctor == null || selected.getId() != currentSelectedDoctor.getId()) return;
                consultationServices = entries;
                List<String> names = new ArrayList<>();
                for (JSONObject item : entries) {
                    names.add(item.optString("name") + " Â· " + DateTimeUtils.formatCurrency(item.optLong("fee")));
                }
                spinnerClinicService.setAdapter(new ArrayAdapter<>(BookAppointmentActivity.this,
                        android.R.layout.simple_spinner_dropdown_item, names));
            }
            @Override public void onError(String message) { showNetworkMessage(message); }
        });
    }

    private void loadTimeSlots() {
        int selection = ++slotQuery;
        btnConfirmBooking.setEnabled(false);
        slotAdapter = null;
        rvTimeSlots.setAdapter(null);
        if (currentSelectedDoctor == null) return;

        int doctorId = currentSelectedDoctor.getId();
        String date = selectedDate;
        JSONObject filter = new JSONObject();
        try {
            filter.put("doctorId", doctorId);
            filter.put("date", date);
        } catch (org.json.JSONException e) {
            showNetworkMessage("KhÃ´ng thá»ƒ gá»­i ngÃ y khÃ¡m.");
            return;
        }
        TcpClient.sendRequest("GET_AVAILABLE_SLOTS", filter, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (selection != slotQuery || isFinishing()) return;
                org.json.JSONArray rows = response.optJSONArray("data");
                List<TimeSlot> available = new ArrayList<>();
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject row = rows.optJSONObject(i);
                    if (row == null || !row.optBoolean("isAvailable")) continue;
                    available.add(new TimeSlot(row.optInt("id"), doctorId, row.optInt("assignmentId"), date, row.optString("slotTime"),
                            row.optInt("maxPatients"), row.optInt("bookedPatients")));
                }
                slotAdapter = new TimeSlotAdapter(BookAppointmentActivity.this, available,
                        slot -> btnConfirmBooking.setEnabled(true));
                rvTimeSlots.setAdapter(slotAdapter);
                if (available.isEmpty()) showNetworkMessage("BÃ¡c sÄ© khÃ´ng cÃ³ khung giá» cÃ²n chá»— trong ngÃ y nÃ y.");
            }

            @Override public void onError(String message) {
                if (selection == slotQuery) showNetworkMessage(message);
            }
        });
    }

    private void showNetworkMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());
        btnConfirmBooking.setOnClickListener(v -> handleConfirmBooking());
    }

    private void handleConfirmBooking() {
        if (currentSelectedDoctor == null) {
            Toast.makeText(this, "Vui lÃ²ng chá»n bÃ¡c sÄ© khÃ¡m!", Toast.LENGTH_SHORT).show();
            return;
        }

        TimeSlot selectedSlot = slotAdapter != null ? slotAdapter.getSelectedSlot() : null;
        if (selectedSlot == null) {
            Toast.makeText(this, "Vui lÃ²ng chá»n 1 khung giá» khÃ¡m cÃ²n trá»‘ng!", Toast.LENGTH_SHORT).show();
            return;
        }

        String symptoms = etSymptoms.getText().toString().trim();
        if (symptoms.isEmpty()) {
            Toast.makeText(this, "Vui lÃ²ng nháº­p triá»‡u chá»©ng hoáº·c lÃ½ do khÃ¡m!", Toast.LENGTH_SHORT).show();
            return;
        }

        Doctor doctor = currentSelectedDoctor;
        String date = selectedDate;
        String slot = selectedSlot.getSlotTime();
        int serviceIndex = spinnerClinicService.getSelectedItemPosition();
        if (serviceIndex < 0 || serviceIndex >= consultationServices.size()) {
            showNetworkMessage("Chá»n dá»‹ch vá»¥ khÃ¡m phÃ¹ há»£p.");
            return;
        }
        JSONObject bookData = new JSONObject();
        try {
            bookData.put("doctorId", doctor.getId());
            if (selectedSlot.getAssignmentId() > 0) bookData.put("assignmentId", selectedSlot.getAssignmentId());
            bookData.put("serviceId", consultationServices.get(serviceIndex).optInt("id"));
            bookData.put("specialtyId", doctor.getSpecialtyId());
            bookData.put("appointmentDate", date);
            bookData.put("timeSlot", slot);
            bookData.put("symptoms", symptoms);
            if (rescheduleAppointment != null) {
                bookData.put("appointmentId", rescheduleAppointment.getId());
                bookData.put("reason", symptoms);
            }
            boolean followUp = staffPlanId > 0 || rbFollowUp.isChecked();
            bookData.put("appointmentType", followUp ? "TÃ¡i khÃ¡m" : "KhÃ¡m láº§n Ä‘áº§u");
            if (followUp) bookData.put("followUpPlanId", staffPlanId > 0 ? staffPlanId : selectedPlanId);
            if (staffPatientId > 0) bookData.put("patientId", staffPatientId);
        } catch (org.json.JSONException e) {
            showNetworkMessage("KhÃ´ng thá»ƒ gá»­i lá»‹ch háº¹n.");
            return;
        }

        btnConfirmBooking.setEnabled(false);
        String action = rescheduleAppointment == null ? "APPOINTMENT_CREATE" : "APPOINTMENT_RESCHEDULE";
        TcpClient.sendRequest(action, bookData, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                showSuccessBookingDialog(response.optString("appointmentCode"), doctor.getFullName(), date, slot);
            }

            @Override
            public void onError(String message) {
                showNetworkMessage(message);
                loadTimeSlots();
            }
        });
    }

    private void showSuccessBookingDialog(String code, String doctorName, String date, String timeSlot) {
        new AlertDialog.Builder(this)
                .setTitle(rescheduleAppointment == null ? "ÄÃ£ Ä‘áº·t lá»‹ch khÃ¡m" : "ÄÃ£ Ä‘á»•i lá»‹ch khÃ¡m")
                .setMessage("â€¢ MÃ£ lá»‹ch háº¹n: " + code + "\n" +
                        "â€¢ BÃ¡c sÄ©: " + doctorName + "\n" +
                        "â€¢ NgÃ y khÃ¡m: " + date + "\n" +
                        "â€¢ Khung giá»: " + timeSlot + "\n\n" +
                        "[Giao thá»©c TCP/IP]: Server Ä‘Ã£ lÆ°u lá»‹ch háº¹n vÃ  cáº¥p mÃ£ sá»‘ thÃ nh cÃ´ng!\nVui lÃ²ng Ä‘áº¿n trÆ°á»›c 15 phÃºt Ä‘á»ƒ lÃ m thá»§ tá»¥c tiáº¿p nháº­n.")
                .setPositiveButton("Xem lá»‹ch háº¹n cá»§a tÃ´i", (dialog, which) -> finish())
                .setCancelable(false)
                .show();
    }
}
