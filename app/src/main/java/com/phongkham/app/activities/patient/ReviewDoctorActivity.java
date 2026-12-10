package com.phongkham.app.activities.patient;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.phongkham.app.R;
import com.phongkham.app.models.Appointment;
import com.phongkham.app.network.TcpClient;

import org.json.JSONException;
import org.json.JSONObject;

public class ReviewDoctorActivity extends AppCompatActivity {
    private ImageView ivBack;
    private TextView tvReviewDoctorInfo;
    private RatingBar ratingBar;
    private EditText etComment;
    private Button btnSubmitReview;

    private Appointment appointment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_review_doctor);

        appointment = (Appointment) getIntent().getSerializableExtra("appointment");

        initViews();
        displayData();
        setupListeners();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvReviewDoctorInfo = findViewById(R.id.tvReviewDoctorInfo);
        ratingBar = findViewById(R.id.ratingBar);
        etComment = findViewById(R.id.etComment);
        btnSubmitReview = findViewById(R.id.btnSubmitReview);
    }

    private void displayData() {
        if (appointment == null) return;
        tvReviewDoctorInfo.setText("Đánh giá buổi khám với: " + appointment.getDoctorName()
                + " (" + appointment.getSpecialtyName() + ")\nNgày khám: " + appointment.getAppointmentDate());

        JSONObject req = new JSONObject();
        try { req.put("appointmentId", appointment.getId()); } catch (JSONException ignored) {}

        TcpClient.sendRequest("REVIEW_GET", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                JSONObject existing = response.optJSONObject("data");
                if (existing != null) {
                    ratingBar.setRating((float) existing.optDouble("rating", 5.0));
                    etComment.setText(existing.optString("comment"));
                    btnSubmitReview.setText("CẬP NHẬT ĐÁNH GIÁ");
                }
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());
        btnSubmitReview.setOnClickListener(v -> {
            if (appointment == null) return;
            float rating = ratingBar.getRating();
            String comment = etComment.getText().toString().trim();

            JSONObject data = new JSONObject();
            try {
                data.put("appointmentId", appointment.getId());
                data.put("rating", rating);
                data.put("comment", comment);
            } catch (JSONException ignored) {}

            TcpClient.sendRequest("REVIEW_SAVE", data, new TcpClient.ResponseCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(ReviewDoctorActivity.this,
                            "Cảm ơn bạn đã gửi đánh giá lên Server TCP!", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onError(String message) {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(ReviewDoctorActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });
    }
}
