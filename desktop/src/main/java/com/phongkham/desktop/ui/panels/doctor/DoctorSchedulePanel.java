package com.phongkham.desktop.ui.panels.doctor;

import com.phongkham.desktop.models.Doctor;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import com.phongkham.desktop.utils.SessionManager;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

public class DoctorSchedulePanel extends JPanel implements Refreshable {
    private final SessionManager session;
    private Doctor doctor;

    private final JTextField txtWorkingDays = UiTheme.textField(24);
    private final JTextField txtBio = UiTheme.textField(24);
    private final JTextField txtLeaveDate = UiTheme.textField(14);
    private final JTextField txtLeaveReason = UiTheme.textField(24);

    public DoctorSchedulePanel(SessionManager session) {
        this.session = session;
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        txtLeaveDate.setText(DateTimeUtils.getTodayDisplay());

        add(UiTheme.sectionTitle("Cấu hình lịch làm việc & Đăng ký nghỉ phép"), BorderLayout.NORTH);

        JPanel card = UiTheme.cardPanel();
        card.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        int r = 0;
        gbc.gridx = 0; gbc.gridy = r; gbc.weightx = 0.25;
        card.add(new JLabel("Ngày làm việc hàng tuần:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.75;
        card.add(txtWorkingDays, gbc);

        r++;
        gbc.gridx = 0; gbc.gridy = r; gbc.weightx = 0.25;
        card.add(new JLabel("Giới thiệu chuyên môn:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.75;
        card.add(txtBio, gbc);

        r++;
        JPanel pSave = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pSave.setOpaque(false);
        JButton btnSave = UiTheme.primaryButton("Lưu lịch & giới thiệu");
        pSave.add(btnSave);
        gbc.gridx = 1; gbc.gridy = r;
        card.add(pSave, gbc);

        r++;
        gbc.gridx = 0; gbc.gridy = r; gbc.weightx = 0.25;
        card.add(new JLabel("Đăng ký nghỉ ngày (dd/MM/yyyy):"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.75;
        card.add(txtLeaveDate, gbc);

        r++;
        gbc.gridx = 0; gbc.gridy = r; gbc.weightx = 0.25;
        card.add(new JLabel("Lý do nghỉ phép:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.75;
        card.add(txtLeaveReason, gbc);

        r++;
        JPanel pLeave = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pLeave.setOpaque(false);
        JButton btnLeave = UiTheme.warningButton("Gửi đăng ký nghỉ");
        pLeave.add(btnLeave);
        gbc.gridx = 1; gbc.gridy = r;
        card.add(pLeave, gbc);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(card, BorderLayout.NORTH);
        add(wrap, BorderLayout.CENTER);

        btnSave.addActionListener(e -> saveSchedule());
        btnLeave.addActionListener(e -> submitLeave());
    }

    @Override
    public void refreshData() {
        ClinicSocketService.listDoctors(new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<Doctor> rows) {
                for (Doctor d : rows) {
                    if (d.getUserId() == session.getUserId()) {
                        doctor = d;
                        txtWorkingDays.setText(d.getWorkingDays());
                        txtBio.setText(d.getBio());
                        break;
                    }
                }
            }

            @Override public void onError(String message) {}
        });
    }

    private void saveSchedule() {
        JSONObject data = new JSONObject();
        if (doctor != null) data.put("id", doctor.getId());
        data.put("workingDays", txtWorkingDays.getText().trim());
        data.put("bio", txtBio.getText().trim());
        TcpClient.sendRequest("DOCTOR_SAVE", data, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(DoctorSchedulePanel.this, "Đã lưu lịch làm việc lên Server TCP!");
            }
            @Override public void onError(String message) {
                UiTheme.showError(DoctorSchedulePanel.this, message);
            }
        });
    }

    private void submitLeave() {
        String date = DateTimeUtils.toApiDate(txtLeaveDate.getText());
        if (date.isEmpty()) {
            UiTheme.showError(this, "Vui lòng nhập ngày muốn đăng ký nghỉ.");
            return;
        }
        String reason = txtLeaveReason.getText().trim().isEmpty() ? "Việc cá nhân" : txtLeaveReason.getText().trim();
        if (!UiTheme.confirm(this, "Đăng ký nghỉ", "Đăng ký nghỉ ngày " + date + " với lý do: " + reason + "?")) return;

        JSONObject data = new JSONObject();
        if (doctor != null) data.put("doctorId", doctor.getId());
        data.put("date", date);
        data.put("available", false);
        data.put("reason", reason);
        TcpClient.sendRequest("DOCTOR_LEAVE_SET", data, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(DoctorSchedulePanel.this, "Đã gửi đăng ký nghỉ ngày " + date + "!");
                txtLeaveReason.setText("");
            }
            @Override public void onError(String message) {
                UiTheme.showError(DoctorSchedulePanel.this, message);
            }
        });
    }
}
