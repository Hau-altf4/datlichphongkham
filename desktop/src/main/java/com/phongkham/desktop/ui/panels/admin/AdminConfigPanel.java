package com.phongkham.desktop.ui.panels.admin;

import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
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

public class AdminConfigPanel extends JPanel implements Refreshable {
    private final JTextField txtMaxPatients = UiTheme.textField(12);
    private final JTextField txtMinHours = UiTheme.textField(12);
    private final JTextField txtClinicName = UiTheme.textField(24);

    public AdminConfigPanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        add(UiTheme.sectionTitle("Cấu hình thông số phòng khám"), BorderLayout.NORTH);

        JPanel card = UiTheme.cardPanel();
        card.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 6, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.25;
        card.add(new JLabel("Số bệnh nhân tối đa mỗi khung giờ:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.75;
        card.add(txtMaxPatients, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.25;
        card.add(new JLabel("Số giờ tối thiểu trước khi đổi/hủy lịch:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.75;
        card.add(txtMinHours, gbc);

        gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0.25;
        card.add(new JLabel("Tên phòng khám:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.75;
        card.add(txtClinicName, gbc);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        JButton btnReload = UiTheme.secondaryButton("Tải lại");
        JButton btnSave = UiTheme.primaryButton("Lưu cấu hình lên Server TCP");
        btns.add(btnReload);
        btns.add(btnSave);

        gbc.gridx = 1; gbc.gridy = 3;
        card.add(btns, gbc);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(card, BorderLayout.NORTH);
        add(wrap, BorderLayout.CENTER);

        btnReload.addActionListener(e -> refreshData());
        btnSave.addActionListener(e -> saveConfig());
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("CLINIC_CONFIG_GET", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject data = response.optJSONObject("data");
                if (data == null) return;
                txtMaxPatients.setText(String.valueOf(data.optInt("maxPatientsPerSlot", 3)));
                txtMinHours.setText(String.valueOf(data.optInt("minHoursCancel", 2)));
                txtClinicName.setText(data.optString("clinicName", "Phòng Khám Tư Nhân Lê Lợi"));
            }

            @Override public void onError(String message) { UiTheme.showError(AdminConfigPanel.this, message); }
        });
    }

    private void saveConfig() {
        try {
            int maxP = Integer.parseInt(txtMaxPatients.getText().trim());
            int minH = Integer.parseInt(txtMinHours.getText().trim());
            String name = txtClinicName.getText().trim();
            if (name.isEmpty()) {
                UiTheme.showError(this, "Tên phòng khám không được để trống!");
                return;
            }
            JSONObject req = new JSONObject();
            req.put("maxPatientsPerSlot", maxP);
            req.put("minHoursCancel", minH);
            req.put("clinicName", name);
            TcpClient.sendRequest("CLINIC_CONFIG_SET", req, new TcpClient.ResponseCallback() {
                @Override public void onSuccess(JSONObject response) {
                    UiTheme.showInfo(AdminConfigPanel.this, "Đã lưu cấu hình lên Server TCP!");
                }
                @Override public void onError(String message) { UiTheme.showError(AdminConfigPanel.this, message); }
            });
        } catch (NumberFormatException ex) {
            UiTheme.showError(this, "Giá trị số không hợp lệ!");
        }
    }
}
