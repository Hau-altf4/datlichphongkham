package com.phongkham.desktop.ui.panels.owner;

import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

public class OwnerDoctorIncomePanel extends JPanel implements Refreshable {
    private final JLabel lblTotalPayout = new JLabel("0 VNĐ");
    private final JLabel lblTotalRetained = new JLabel("0 VNĐ");
    private final List<JSONObject> rows = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Bác sĩ", "Chuyên khoa", "Hoa hồng (%)", "Số ca", "Doanh thu", "Thực nhận BS"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public OwnerDoctorIncomePanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel top = new JPanel(new BorderLayout(8, 8));
        top.setOpaque(false);
        top.add(UiTheme.sectionTitle("Thu nhập & Hoa hồng Bác sĩ"), BorderLayout.NORTH);

        JPanel cards = new JPanel(new GridLayout(1, 2, 12, 10));
        cards.setOpaque(false);
        cards.add(UiTheme.metricCard("Tổng chi trả bác sĩ", lblTotalPayout, UiTheme.DANGER));
        cards.add(UiTheme.metricCard("Phần phòng khám giữ lại", lblTotalRetained, UiTheme.SUCCESS));
        top.add(cards, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        JButton btnRate = UiTheme.primaryButton("Đặt % hoa hồng");
        JButton btnPay = UiTheme.successButton("Ghi nhận chi trả");
        actions.add(btnRefresh);
        actions.add(btnRate);
        actions.add(btnPay);
        top.add(actions, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnRefresh.addActionListener(e -> refreshData());
        btnRate.addActionListener(e -> adjustRate());
        btnPay.addActionListener(e -> payoutDoctor());
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("OWNER_DOCTOR_INCOME_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                lblTotalPayout.setText(DateTimeUtils.formatCurrency(response.optDouble("totalPayout", 0)));
                lblTotalRetained.setText(DateTimeUtils.formatCurrency(response.optDouble("totalRetained", 0)));
                rows.clear();
                model.setRowCount(0);
                JSONArray data = response.optJSONArray("data");
                for (int i = 0; data != null && i < data.length(); i++) {
                    JSONObject doc = data.optJSONObject(i);
                    if (doc == null) continue;
                    rows.add(doc);
                    String degree = doc.optString("degree");
                    model.addRow(new Object[]{
                            doc.optInt("id"),
                            (degree.isEmpty() ? "" : degree + " ") + doc.optString("fullName"),
                            doc.optString("specialtyName"),
                            doc.optInt("commissionRate", 70) + "%",
                            doc.optInt("appointmentCount", 0),
                            DateTimeUtils.formatCurrency(doc.optDouble("revenue", 0)),
                            DateTimeUtils.formatCurrency(doc.optDouble("payout", 0))
                    });
                }
            }

            @Override public void onError(String message) { UiTheme.showError(OwnerDoctorIncomePanel.this, message); }
        });
    }

    private JSONObject selected() {
        int r = table.getSelectedRow();
        return (r >= 0 && r < rows.size()) ? rows.get(r) : null;
    }

    private void adjustRate() {
        JSONObject doc = selected();
        if (doc == null) { UiTheme.showError(this, "Vui lòng chọn một bác sĩ."); return; }
        String raw = JOptionPane.showInputDialog(this,
                "Nhập tỷ lệ hoa hồng % (0 - 100) cho " + doc.optString("fullName") + ":",
                String.valueOf(doc.optInt("commissionRate", 70)));
        if (raw == null) return;
        try {
            int rate = Integer.parseInt(raw.trim());
            JSONObject req = new JSONObject();
            req.put("doctorId", doc.optInt("id"));
            req.put("rate", rate);
            TcpClient.sendRequest("DOCTOR_COMMISSION_SET", req, new TcpClient.ResponseCallback() {
                @Override public void onSuccess(JSONObject response) {
                    UiTheme.showInfo(OwnerDoctorIncomePanel.this, "Đã cập nhật tỷ lệ " + rate + "%!");
                    refreshData();
                }
                @Override public void onError(String message) { UiTheme.showError(OwnerDoctorIncomePanel.this, message); }
            });
        } catch (NumberFormatException ex) {
            UiTheme.showError(this, "Giá trị % không hợp lệ.");
        }
    }

    private void payoutDoctor() {
        JSONObject doc = selected();
        if (doc == null) { UiTheme.showError(this, "Vui lòng chọn một bác sĩ."); return; }
        double amount = doc.optDouble("payout", 0);
        if (!UiTheme.confirm(this, "Xác nhận chi trả",
                "Ghi nhận chi trả " + DateTimeUtils.formatCurrency(amount) + " cho " + doc.optString("fullName") + "?")) return;
        JSONObject req = new JSONObject();
        req.put("doctorId", doc.optInt("id"));
        req.put("amount", amount);
        TcpClient.sendRequest("DOCTOR_PAYOUT_LOG", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(OwnerDoctorIncomePanel.this, "Đã ghi nhận chi trả thu nhập!");
            }
            @Override public void onError(String message) { UiTheme.showError(OwnerDoctorIncomePanel.this, message); }
        });
    }
}
