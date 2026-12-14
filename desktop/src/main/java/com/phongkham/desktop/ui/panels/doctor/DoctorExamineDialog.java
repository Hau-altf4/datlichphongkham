package com.phongkham.desktop.ui.panels.doctor;

import com.phongkham.desktop.models.Appointment;
import com.phongkham.desktop.models.PrescriptionItem;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

public class DoctorExamineDialog extends JDialog {
    private final Appointment appointment;
    private final Runnable onUpdated;

    private final JTextArea txtHistory = new JTextArea(6, 30);
    private final JTextArea txtVitals = new JTextArea(4, 30);

    private final JTextField txtSymptoms = UiTheme.textField(28);
    private final JTextField txtDifferential = UiTheme.textField(28);
    private final JTextField txtDiagnosis = UiTheme.textField(28);
    private final JTextField txtTests = UiTheme.textField(28);
    private final JTextField txtNotes = UiTheme.textField(28);
    private final JTextField txtFollowUpDate = UiTheme.textField(14);

    private final List<PrescriptionItem> rxItems = new ArrayList<>();
    private final DefaultTableModel rxModel = new DefaultTableModel(
            new String[]{"Tên thuốc", "SL", "ĐVT", "Liều dùng", "Hướng dẫn"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable tblRx = new JTable(rxModel);

    private final JButton btnAddMed = UiTheme.secondaryButton("+ Thêm thuốc");
    private final JButton btnServices = UiTheme.secondaryButton("Chỉ định dịch vụ");
    private final JButton btnRefer = UiTheme.warningButton("Chuyển viện");
    private final JButton btnAmend = UiTheme.secondaryButton("Bổ sung hồ sơ");
    private final JButton btnFinalize = UiTheme.successButton("Hoàn tất khám & Lưu hồ sơ");

    public DoctorExamineDialog(Frame owner, Appointment appointment, Runnable onUpdated) {
        super(owner, "Khám bệnh — " + appointment.getPatientName() + " (" + appointment.getAppointmentCode() + ")", true);
        this.appointment = appointment;
        this.onUpdated = onUpdated;

        setSize(960, 680);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(new EmptyBorder(12, 14, 12, 14));
        root.setBackground(UiTheme.BG_PAGE);

        JPanel left = UiTheme.cardPanel();
        left.setLayout(new BorderLayout(6, 8));
        txtHistory.setEditable(false);
        txtHistory.setLineWrap(true);
        txtHistory.setWrapStyleWord(true);
        txtVitals.setEditable(false);
        txtVitals.setLineWrap(true);
        txtVitals.setWrapStyleWord(true);

        JScrollPane spHist = new JScrollPane(txtHistory);
        spHist.setBorder(BorderFactory.createTitledBorder("Tiền sử, dị ứng & Lịch sử khám"));
        JScrollPane spVit = new JScrollPane(txtVitals);
        spVit.setBorder(BorderFactory.createTitledBorder("Dấu hiệu sinh tồn"));
        left.add(spHist, BorderLayout.CENTER);
        left.add(spVit, BorderLayout.SOUTH);

        JPanel right = UiTheme.cardPanel();
        right.setLayout(new BorderLayout(8, 8));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        String[] labels = {"Triệu chứng:", "Chẩn đoán phân biệt:", "Chẩn đoán xác định (*):",
                "Chỉ định CLS:", "Lời dặn bác sĩ:", "Ngày tái khám (dd/MM/yyyy):"};
        JTextField[] fields = {txtSymptoms, txtDifferential, txtDiagnosis, txtTests, txtNotes, txtFollowUpDate};
        for (int i = 0; i < labels.length; i++) {
            gbc.gridx = 0; gbc.gridy = i; gbc.weightx = 0.28;
            form.add(new JLabel(labels[i]), gbc);
            gbc.gridx = 1; gbc.weightx = 0.72;
            form.add(fields[i], gbc);
        }

        JPanel rxWrap = new JPanel(new BorderLayout(4, 4));
        rxWrap.setOpaque(false);
        rxWrap.setBorder(BorderFactory.createTitledBorder("Đơn thuốc"));
        JPanel rxTop = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rxTop.setOpaque(false);
        JButton btnRemoveMed = UiTheme.dangerButton("Xóa thuốc chọn");
        btnRemoveMed.addActionListener(e -> {
            int r = tblRx.getSelectedRow();
            if (r >= 0 && r < rxItems.size()) {
                rxItems.remove(r);
                rxModel.removeRow(r);
            }
        });
        rxTop.add(btnAddMed);
        rxTop.add(btnRemoveMed);
        rxWrap.add(rxTop, BorderLayout.NORTH);
        rxWrap.add(UiTheme.scrollTable(tblRx), BorderLayout.CENTER);

        right.add(form, BorderLayout.NORTH);
        right.add(rxWrap, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.36);
        split.setBorder(null);
        root.add(split, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        JButton btnClose = UiTheme.secondaryButton("Đóng");
        btnClose.addActionListener(e -> dispose());
        footer.add(btnServices);
        footer.add(btnRefer);
        footer.add(btnAmend);
        footer.add(btnFinalize);
        footer.add(btnClose);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);

        btnAddMed.addActionListener(e -> addMedicine());
        btnServices.addActionListener(e -> showServices());
        btnRefer.addActionListener(e -> referPatient());
        btnAmend.addActionListener(e -> amendRecord());
        btnFinalize.addActionListener(e -> finalizeExam());

        loadContext();
    }

    private void loadContext() {
        txtSymptoms.setText(appointment.getSymptoms());
        btnFinalize.setEnabled(false);
        btnRefer.setVisible(false);
        btnServices.setVisible(false);
        btnAmend.setVisible(false);
        btnAddMed.setEnabled(false);

        ClinicSocketService.appointmentAction("CLINICAL_GET_CONTEXT", appointment.getId(), null, null,
                new TcpClient.ResponseCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        JSONObject ctx = response.optJSONObject("data");
                        if (ctx == null) return;
                        StringBuilder history = new StringBuilder();
                        history.append("Tiền sử: ").append(ctx.optString("history", "Chưa ghi"))
                                .append("\nDị ứng: ").append(ctx.optString("allergies", "Chưa ghi"));
                        if (!ctx.optString("assistantNote").isBlank()) {
                            history.append("\nGhi chú phụ tá: ").append(ctx.optString("assistantNote"));
                        }
                        JSONArray prev = ctx.optJSONArray("previous");
                        for (int i = 0; prev != null && i < prev.length(); i++) {
                            JSONObject row = prev.optJSONObject(i);
                            if (row != null) history.append("\n• ").append(DateTimeUtils.formatDate(row.optString("date")))
                                    .append(" · ").append(row.optString("diagnosis"));
                        }
                        JSONArray amendments = ctx.optJSONArray("amendments");
                        for (int i = 0; amendments != null && i < amendments.length(); i++) {
                            JSONObject u = amendments.optJSONObject(i);
                            if (u != null) history.append("\n[Bổ sung ").append(u.optString("createdAt")).append("]: ")
                                    .append(u.optString("content"));
                        }
                        txtHistory.setText(history.toString());

                        JSONObject vitals = ctx.optJSONObject("vitals");
                        txtVitals.setText(vitals == null ? "Chưa ghi dấu hiệu sinh tồn." :
                                "Huyết áp: " + vitals.optString("bloodPressure") + " mmHg\n"
                                        + "Chiều cao: " + vitals.optString("height") + " cm · Cân nặng: " + vitals.optString("weight") + " kg\n"
                                        + "Nhịp tim: " + vitals.optString("heartRate") + " · Nhiệt độ: " + vitals.optString("temperature") + " °C\n"
                                        + "SpO₂: " + vitals.optString("spo2") + "%");

                        JSONObject rec = ctx.optJSONObject("record");
                        btnAmend.setVisible(rec != null);
                        if (rec == null && !Appointment.STATUS_COMPLETED.equals(appointment.getStatus())) {
                            btnFinalize.setEnabled(true);
                            btnRefer.setVisible(true);
                            btnServices.setVisible(true);
                            btnAddMed.setEnabled(true);
                            return;
                        }
                        if (rec != null) {
                            txtSymptoms.setText(rec.optString("symptoms"));
                            txtDifferential.setText(rec.optString("differentialDiagnosis"));
                            txtDiagnosis.setText(rec.optString("diagnosis"));
                            txtTests.setText(rec.optString("tests"));
                            txtNotes.setText(rec.optString("notes"));
                            txtFollowUpDate.setText(DateTimeUtils.formatDate(rec.optString("followUpDate")));
                            rxItems.clear();
                            rxModel.setRowCount(0);
                            for (PrescriptionItem item : ClinicSocketService.readPrescription(rec.optJSONArray("prescription"))) {
                                rxItems.add(item);
                                rxModel.addRow(new Object[]{item.getMedicineName(), item.getQuantity(), item.getUnit(),
                                        item.getDosage(), item.getInstructions()});
                            }
                        }
                        for (JTextField f : new JTextField[]{txtSymptoms, txtDifferential, txtDiagnosis, txtTests, txtNotes, txtFollowUpDate}) {
                            f.setEditable(false);
                        }
                    }

                    @Override
                    public void onError(String message) {
                        UiTheme.showError(DoctorExamineDialog.this, message);
                    }
                });
    }

    private void addMedicine() {
        JTextField name = UiTheme.textField(18);
        JTextField qty = UiTheme.textField(6); qty.setText("10");
        JTextField unit = UiTheme.textField(8); unit.setText("viên");
        JTextField dosage = UiTheme.textField(16);
        JTextField instr = UiTheme.textField(18); instr.setText("Uống sau ăn");
        JPanel p = new JPanel(new GridLayout(5, 2, 8, 6));
        p.add(new JLabel("Tên thuốc:")); p.add(name);
        p.add(new JLabel("Số lượng:")); p.add(qty);
        p.add(new JLabel("Đơn vị:")); p.add(unit);
        p.add(new JLabel("Liều dùng:")); p.add(dosage);
        p.add(new JLabel("Hướng dẫn:")); p.add(instr);
        if (JOptionPane.showConfirmDialog(this, p, "Kê thêm thuốc", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        if (name.getText().trim().isEmpty()) {
            UiTheme.showError(this, "Vui lòng nhập tên thuốc!");
            return;
        }
        int q = 1;
        try { q = Integer.parseInt(qty.getText().trim()); } catch (Exception ignored) {}
        String u = unit.getText().trim().isEmpty() ? "viên" : unit.getText().trim();
        PrescriptionItem item = new PrescriptionItem(name.getText().trim(), q, u, dosage.getText().trim(), instr.getText().trim());
        rxItems.add(item);
        rxModel.addRow(new Object[]{item.getMedicineName(), item.getQuantity(), item.getUnit(), item.getDosage(), item.getInstructions()});
    }

    private void showServices() {
        ClinicSocketService.appointmentAction("CLINICAL_GET_CONTEXT", appointment.getId(), null, null,
                new TcpClient.ResponseCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        JSONObject ctx = response.optJSONObject("data");
                        JSONArray orders = ctx == null ? null : ctx.optJSONArray("serviceOrders");
                        List<String> labels = new ArrayList<>();
                        int count = orders == null ? 0 : orders.length();
                        for (int i = 0; i < count; i++) {
                            JSONObject o = orders.optJSONObject(i);
                            labels.add(o.optString("name") + ("ORDERED".equals(o.optString("status")) ? " · Chờ thực hiện" : " · Đã thực hiện"));
                        }
                        labels.add("+ Thêm chỉ định mới");
                        JComboBox<String> cbo = UiTheme.comboBox(labels.toArray(new String[0]));
                        if (JOptionPane.showConfirmDialog(DoctorExamineDialog.this, cbo, "Dịch vụ của lần khám",
                                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                        int idx = cbo.getSelectedIndex();
                        if (idx == count) selectNewService();
                        else if (orders != null && "ORDERED".equals(orders.optJSONObject(idx).optString("status"))) {
                            JSONObject o = orders.optJSONObject(idx);
                            int act = JOptionPane.showOptionDialog(DoctorExamineDialog.this, o.optString("name"), "Thao tác chỉ định",
                                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                                    new String[]{"Ghi kết quả", "Hủy chỉ định", "Đóng"}, "Đóng");
                            if (act == 0) captureResult(o);
                            else if (act == 1) cancelOrder(o);
                        }
                    }

                    @Override public void onError(String message) { UiTheme.showError(DoctorExamineDialog.this, message); }
                });
    }

    private void selectNewService() {
        ClinicSocketService.appointmentAction("SERVICE_LIST", appointment.getId(), null, null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray cat = response.optJSONArray("data");
                if (cat == null || cat.length() == 0) return;
                String[] names = new String[cat.length()];
                for (int i = 0; i < names.length; i++) names[i] = cat.optJSONObject(i).optString("name");
                JComboBox<String> cbo = UiTheme.comboBox(names);
                if (JOptionPane.showConfirmDialog(DoctorExamineDialog.this, cbo, "Chỉ định dịch vụ",
                        JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                JSONObject svc = cat.optJSONObject(cbo.getSelectedIndex());
                JTextField reason = UiTheme.textField(18);
                JTextField provider = UiTheme.textField(18);
                JPanel p = new JPanel(new GridLayout(2, 2, 8, 6));
                p.add(new JLabel("Lý do lâm sàng:")); p.add(reason);
                p.add(new JLabel(svc.optBoolean("inHouse") ? "Cơ sở ngoài (nếu có):" : "Nơi thực hiện ngoài:")); p.add(provider);
                if (JOptionPane.showConfirmDialog(DoctorExamineDialog.this, p, "Chỉ định " + svc.optString("name"),
                        JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                submitService("SERVICE_ORDER_CREATE", "serviceId", svc.optInt("id"),
                        "reason", reason.getText().trim(), provider.getText().trim());
            }

            @Override public void onError(String message) { UiTheme.showError(DoctorExamineDialog.this, message); }
        });
    }

    private void captureResult(JSONObject order) {
        JTextField result = UiTheme.textField(20);
        JTextField provider = UiTheme.textField(20);
        provider.setText(order.optString("externalProvider"));
        JPanel p = new JPanel(new GridLayout(2, 2, 8, 6));
        p.add(new JLabel("Kết quả thực hiện:")); p.add(result);
        p.add(new JLabel("Cơ sở ngoài (nếu có):")); p.add(provider);
        if (JOptionPane.showConfirmDialog(this, p, order.optString("name"), JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        submitService("SERVICE_ORDER_COMPLETE", "orderId", order.optInt("id"),
                "resultText", result.getText().trim(), provider.getText().trim());
    }

    private void cancelOrder(JSONObject order) {
        String reason = JOptionPane.showInputDialog(this, "Lý do hủy chỉ định:");
        if (reason == null) return;
        submitService("SERVICE_ORDER_CANCEL", "orderId", order.optInt("id"), "reason", reason.trim(), "");
    }

    private void submitService(String action, String idField, int id, String detailField, String detail, String provider) {
        JSONObject data = new JSONObject();
        data.put("appointmentId", appointment.getId());
        data.put(idField, id);
        data.put(detailField, detail);
        data.put("externalProvider", provider);
        TcpClient.sendRequest(action, data, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) { showServices(); }
            @Override public void onError(String message) { UiTheme.showError(DoctorExamineDialog.this, message); }
        });
    }

    private void referPatient() {
        JTextField dest = UiTheme.textField(20);
        JTextField reason = UiTheme.textField(20);
        JComboBox<String> urgency = UiTheme.comboBox(new String[]{"Vượt khả năng thực hiện", "Khẩn cấp"});
        JPanel p = new JPanel(new GridLayout(3, 2, 8, 6));
        p.add(new JLabel("Bệnh viện tiếp nhận:")); p.add(dest);
        p.add(new JLabel("Lý do chuyển viện:")); p.add(reason);
        p.add(new JLabel("Mức độ:")); p.add(urgency);
        if (JOptionPane.showConfirmDialog(this, p, "Lập phiếu chuyển viện", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        JSONObject data = new JSONObject();
        data.put("appointmentId", appointment.getId());
        data.put("destination", dest.getText().trim());
        data.put("reason", reason.getText().trim());
        data.put("urgency", urgency.getSelectedIndex() == 1 ? "URGENT" : "OUTSIDE_CAPACITY");
        TcpClient.sendRequest("REFERRAL_CREATE", data, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(DoctorExamineDialog.this, "Đã lập phiếu chuyển viện.");
                dispose();
                if (onUpdated != null) onUpdated.run();
            }
            @Override public void onError(String message) { UiTheme.showError(DoctorExamineDialog.this, message); }
        });
    }

    private void amendRecord() {
        JTextField reason = UiTheme.textField(22);
        JTextField content = UiTheme.textField(22);
        JPanel p = new JPanel(new GridLayout(2, 2, 8, 6));
        p.add(new JLabel("Lý do bổ sung:")); p.add(reason);
        p.add(new JLabel("Nội dung bổ sung:")); p.add(content);
        if (JOptionPane.showConfirmDialog(this, p, "Bổ sung hồ sơ đã khóa", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        JSONObject data = new JSONObject();
        data.put("appointmentId", appointment.getId());
        data.put("reason", reason.getText().trim());
        data.put("content", content.getText().trim());
        TcpClient.sendRequest("MEDICAL_RECORD_AMEND", data, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) { loadContext(); }
            @Override public void onError(String message) { UiTheme.showError(DoctorExamineDialog.this, message); }
        });
    }

    private void finalizeExam() {
        String diagnosis = txtDiagnosis.getText().trim();
        if (diagnosis.isEmpty()) {
            UiTheme.showError(this, "Vui lòng nhập chẩn đoán xác định!");
            return;
        }
        JSONObject record = new JSONObject();
        record.put("appointmentId", appointment.getId());
        record.put("symptoms", txtSymptoms.getText().trim());
        record.put("differentialDiagnosis", txtDifferential.getText().trim());
        record.put("diagnosis", diagnosis);
        record.put("tests", txtTests.getText().trim());
        record.put("notes", txtNotes.getText().trim());
        record.put("followUpDate", DateTimeUtils.toApiDate(txtFollowUpDate.getText()));
        JSONArray rx = new JSONArray();
        for (PrescriptionItem item : rxItems) {
            JSONObject line = new JSONObject();
            line.put("name", item.getMedicineName());
            line.put("quantity", item.getQuantity());
            line.put("unit", item.getUnit());
            line.put("dosage", item.getDosage());
            line.put("instructions", item.getInstructions());
            rx.put(line);
        }
        record.put("prescription", rx);

        btnFinalize.setEnabled(false);
        TcpClient.sendRequest("MEDICAL_RECORD_FINALIZE", record, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                UiTheme.showInfo(DoctorExamineDialog.this, "Đã lưu bệnh án & đơn thuốc thành công!");
                dispose();
                if (onUpdated != null) onUpdated.run();
            }

            @Override
            public void onError(String message) {
                btnFinalize.setEnabled(true);
                UiTheme.showError(DoctorExamineDialog.this, message);
            }
        });
    }
}
