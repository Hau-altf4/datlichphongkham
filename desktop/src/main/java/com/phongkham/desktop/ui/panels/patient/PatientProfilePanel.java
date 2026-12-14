package com.phongkham.desktop.ui.panels.patient;

import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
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

public class PatientProfilePanel extends JPanel implements Refreshable {
    private final JTextField txtFullName = UiTheme.textField(24);
    private final JTextField txtPhone = UiTheme.textField(24);
    private final JTextField txtEmail = UiTheme.textField(24);
    private final JTextField txtBirthDate = UiTheme.textField(24);
    private final JTextField txtGender = UiTheme.textField(24);
    private final JTextField txtInsurance = UiTheme.textField(24);
    private final JTextField txtAddress = UiTheme.textField(24);
    private final JTextField txtHistory = UiTheme.textField(24);
    private final JTextField txtAllergies = UiTheme.textField(24);
    private final JButton btnSave = UiTheme.primaryButton("Lưu hồ sơ");

    public PatientProfilePanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        add(UiTheme.sectionTitle("Hồ sơ bệnh nhân"), BorderLayout.NORTH);

        txtFullName.setEditable(false);
        txtPhone.setEditable(false);
        txtEmail.setEditable(false);

        JPanel card = UiTheme.cardPanel();
        card.setLayout(new BorderLayout(10, 12));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        String[] labels = {"Họ và tên:", "Số điện thoại:", "Email:", "Ngày sinh (dd/MM/yyyy):",
                "Giới tính:", "Số BHYT:", "Địa chỉ:", "Tiền sử bệnh:", "Dị ứng:"};
        JTextField[] fields = {txtFullName, txtPhone, txtEmail, txtBirthDate, txtGender,
                txtInsurance, txtAddress, txtHistory, txtAllergies};
        for (int i = 0; i < labels.length; i++) {
            gbc.gridx = 0; gbc.gridy = i; gbc.weightx = 0.22;
            form.add(new JLabel(labels[i]), gbc);
            gbc.gridx = 1; gbc.weightx = 0.78;
            form.add(fields[i], gbc);
        }

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton btnReload = UiTheme.secondaryButton("Tải lại");
        actions.add(btnReload);
        actions.add(btnSave);

        card.add(form, BorderLayout.NORTH);
        card.add(actions, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);

        btnReload.addActionListener(e -> refreshData());
        btnSave.addActionListener(e -> saveProfile());
    }

    @Override
    public void refreshData() {
        btnSave.setEnabled(false);
        TcpClient.sendRequest("PATIENT_PROFILE_GET", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject p = response.optJSONObject("data");
                if (p == null) return;
                txtFullName.setText(p.optString("fullName"));
                txtPhone.setText(p.optString("phone"));
                txtEmail.setText(p.optString("email"));
                txtBirthDate.setText(DateTimeUtils.formatDate(p.optString("birthDate")));
                txtGender.setText(p.optString("gender"));
                txtInsurance.setText(p.optString("insuranceNumber"));
                txtAddress.setText(p.optString("address"));
                txtHistory.setText(p.optString("medicalHistory"));
                txtAllergies.setText(p.optString("allergies"));
                btnSave.setEnabled(true);
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(PatientProfilePanel.this, message);
            }
        });
    }

    private void saveProfile() {
        JSONObject data = new JSONObject();
        data.put("birthDate", DateTimeUtils.toApiDate(txtBirthDate.getText()));
        data.put("gender", txtGender.getText().trim());
        data.put("insuranceNumber", txtInsurance.getText().trim());
        data.put("address", txtAddress.getText().trim());
        data.put("medicalHistory", txtHistory.getText().trim());
        data.put("allergies", txtAllergies.getText().trim());
        btnSave.setEnabled(false);
        TcpClient.sendRequest("PATIENT_PROFILE_UPDATE", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                btnSave.setEnabled(true);
                UiTheme.showInfo(PatientProfilePanel.this, "Đã cập nhật hồ sơ thành công!");
            }

            @Override
            public void onError(String message) {
                btnSave.setEnabled(true);
                UiTheme.showError(PatientProfilePanel.this, message);
            }
        });
    }
}
