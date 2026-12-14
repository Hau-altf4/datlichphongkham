package com.phongkham.desktop.ui.panels.staff;

import com.phongkham.desktop.models.Doctor;
import com.phongkham.desktop.models.TimeSlot;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

public class StaffCreateBookingPanel extends JPanel implements Refreshable {
    private final JTextField txtName = UiTheme.textField(20);
    private final JTextField txtPhone = UiTheme.textField(16);
    private final JTextField txtBirthDate = UiTheme.textField(12);
    private final JCheckBox chkSharedPhone = new JCheckBox("Đã xác nhận hồ sơ dùng chung SĐT");
    private final JComboBox<String> cboDoctor = new JComboBox<>();
    private final JComboBox<String> cboService = new JComboBox<>();
    private final JTextField txtDate = UiTheme.textField(12);
    private final JTextField txtSymptoms = UiTheme.textField(24);
    private final JPanel slotsGrid = new JPanel(new GridLayout(0, 4, 8, 8));
    private final JButton btnSubmit = UiTheme.successButton("Tạo lịch hẹn tại quầy");

    private final List<Doctor> doctors = new ArrayList<>();
    private final List<JSONObject> services = new ArrayList<>();
    private JSONObject selectedProfile;
    private TimeSlot selectedSlot;
    private boolean updatingDoctors;
    private int slotQuerySeq;

    public StaffCreateBookingPanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        txtDate.setText(DateTimeUtils.getTodayDisplay());

        JPanel bar = UiTheme.wrapBar();
        JButton btnLookup = UiTheme.primaryButton("Tra cứu hồ sơ bệnh nhân");
        bar.add(btnLookup);
        JPanel top = UiTheme.pageHeader("Đặt lịch hộ bệnh nhân / Khách vãng lai", bar);
        add(top, BorderLayout.NORTH);

        JPanel card = UiTheme.cardPanel();
        card.setLayout(new BorderLayout(10, 10));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        int r = 0;
        addRow(form, gbc, r++, "Họ tên bệnh nhân (*):", txtName);
        addRow(form, gbc, r++, "Số điện thoại (*):", txtPhone);
        addRow(form, gbc, r++, "Ngày sinh (dd/MM/yyyy):", txtBirthDate);
        chkSharedPhone.setOpaque(false);
        addRow(form, gbc, r++, "Xác minh SĐT chung:", chkSharedPhone);
        addRow(form, gbc, r++, "Bác sĩ:", cboDoctor);
        addRow(form, gbc, r++, "Dịch vụ khám:", cboService);

        JPanel dateRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        dateRow.setOpaque(false);
        dateRow.add(txtDate);
        JButton btnSlots = UiTheme.secondaryButton("Tải khung giờ");
        dateRow.add(btnSlots);
        addRow(form, gbc, r++, "Ngày khám (dd/MM/yyyy):", dateRow);
        addRow(form, gbc, r++, "Triệu chứng / Ghi chú:", txtSymptoms);

        JPanel slotsWrap = new JPanel(new BorderLayout(6, 6));
        slotsWrap.setOpaque(false);
        slotsWrap.setBorder(BorderFactory.createTitledBorder("Khung giờ còn trống"));
        slotsGrid.setBackground(Color.WHITE);
        slotsWrap.add(new JScrollPane(slotsGrid), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bottom.setOpaque(false);
        bottom.add(btnSubmit);

        card.add(form, BorderLayout.NORTH);
        card.add(slotsWrap, BorderLayout.CENTER);
        card.add(bottom, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);

        btnLookup.addActionListener(e -> lookupPatient());
        cboDoctor.addActionListener(e -> {
            if (!updatingDoctors) onDoctorChanged();
        });
        btnSlots.addActionListener(e -> loadSlots());
        txtDate.addActionListener(e -> loadSlots());
        btnSubmit.addActionListener(e -> submit());
    }

    private void addRow(JPanel p, GridBagConstraints gbc, int row, String label, java.awt.Component comp) {
        gbc.gridx = 0; gbc.gridy = row; gbc.weightx = 0.24;
        p.add(new JLabel(label), gbc);
        gbc.gridx = 1; gbc.weightx = 0.76;
        p.add(comp, gbc);
    }

    @Override
    public void refreshData() {
        ClinicSocketService.listDoctors(new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<Doctor> rows) {
                doctors.clear();
                doctors.addAll(rows);
                updatingDoctors = true;
                cboDoctor.removeAllItems();
                for (Doctor d : doctors) cboDoctor.addItem(d.getFullName() + " (" + d.getSpecialtyName() + ")");
                updatingDoctors = false;
                onDoctorChanged();
            }

            @Override public void onError(String message) { UiTheme.showError(StaffCreateBookingPanel.this, message); }
        });
    }

    private Doctor currentDoctor() {
        int i = cboDoctor.getSelectedIndex();
        return (i >= 0 && i < doctors.size()) ? doctors.get(i) : null;
    }

    private void onDoctorChanged() {
        Doctor doc = currentDoctor();
        if (doc == null) return;
        services.clear();
        cboService.removeAllItems();
        ClinicSocketService.consultationServices(doc.getSpecialtyId(), new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<JSONObject> rows) {
                services.clear();
                services.addAll(rows);
                cboService.removeAllItems();
                for (JSONObject item : rows) {
                    cboService.addItem(item.optString("name") + " · " + DateTimeUtils.formatCurrency(item.optLong("fee")));
                }
            }

            @Override public void onError(String message) { UiTheme.showError(StaffCreateBookingPanel.this, message); }
        });
        loadSlots();
    }

    private void loadSlots() {
        int q = ++slotQuerySeq;
        selectedSlot = null;
        btnSubmit.setEnabled(false);
        slotsGrid.removeAll();
        Doctor doc = currentDoctor();
        if (doc == null) {
            slotsGrid.revalidate();
            slotsGrid.repaint();
            return;
        }
        String date = DateTimeUtils.toApiDate(txtDate.getText());
        JSONObject req = new JSONObject();
        req.put("doctorId", doc.getId());
        req.put("date", date);
        TcpClient.sendRequest("GET_AVAILABLE_SLOTS", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (q != slotQuerySeq) return;
                JSONArray rows = response.optJSONArray("data");
                ButtonGroup bg = new ButtonGroup();
                int added = 0;
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject r = rows.optJSONObject(i);
                    if (r == null || !r.optBoolean("isAvailable")) continue;
                    TimeSlot ts = new TimeSlot(r.optInt("id"), doc.getId(), r.optInt("assignmentId"), date,
                            r.optString("slotTime"), r.optInt("maxPatients"), r.optInt("bookedPatients"));
                    JToggleButton tb = new JToggleButton(ts.getSlotTime() + " (" + ts.getBookedPatients() + "/" + ts.getMaxPatients() + ")");
                    tb.addActionListener(e -> {
                        selectedSlot = ts;
                        btnSubmit.setEnabled(true);
                    });
                    bg.add(tb);
                    slotsGrid.add(tb);
                    added++;
                }
                if (added == 0) slotsGrid.add(new JLabel("Không có khung giờ còn chỗ trong ngày " + date));
                slotsGrid.revalidate();
                slotsGrid.repaint();
            }

            @Override public void onError(String message) { if (q == slotQuerySeq) UiTheme.showError(StaffCreateBookingPanel.this, message); }
        });
    }

    private void lookupPatient() {
        JTextField phone = UiTheme.textField(14); phone.setText(txtPhone.getText().trim());
        JTextField code = UiTheme.textField(14);
        JTextField name = UiTheme.textField(18); name.setText(txtName.getText().trim());
        JTextField birth = UiTheme.textField(12); birth.setText(txtBirthDate.getText().trim());
        JPanel p = new JPanel(new GridLayout(4, 2, 8, 6));
        p.add(new JLabel("Số điện thoại:")); p.add(phone);
        p.add(new JLabel("Mã bệnh nhân:")); p.add(code);
        p.add(new JLabel("Họ tên:")); p.add(name);
        p.add(new JLabel("Ngày sinh (dd/MM/yyyy):")); p.add(birth);
        if (JOptionPane.showConfirmDialog(this, p, "Tra cứu hồ sơ bệnh nhân", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        JSONObject req = new JSONObject();
        req.put("phone", phone.getText().trim());
        req.put("patientCode", code.getText().trim());
        req.put("fullName", name.getText().trim());
        req.put("birthDate", DateTimeUtils.toApiDate(birth.getText()));
        TcpClient.sendRequest("PATIENT_LOOKUP", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray rows = response.optJSONArray("data");
                if (rows == null || rows.length() == 0) {
                    UiTheme.showInfo(StaffCreateBookingPanel.this, "Chưa tìm thấy hồ sơ. Có thể tiếp tục tạo hồ sơ vãng lai.");
                    return;
                }
                String[] labels = new String[rows.length()];
                for (int i = 0; i < labels.length; i++) {
                    JSONObject row = rows.optJSONObject(i);
                    labels[i] = row.optString("patientCode") + " · " + row.optString("fullName")
                            + " · " + row.optString("phone") + " · " + DateTimeUtils.formatDate(row.optString("birthDate"));
                }
                JComboBox<String> cbo = UiTheme.comboBox(labels);
                if (JOptionPane.showConfirmDialog(StaffCreateBookingPanel.this, cbo, "Chọn hồ sơ bệnh nhân",
                        JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                selectedProfile = rows.optJSONObject(cbo.getSelectedIndex());
                txtName.setText(selectedProfile.optString("fullName"));
                txtPhone.setText(selectedProfile.optString("phone"));
                txtBirthDate.setText(DateTimeUtils.formatDate(selectedProfile.optString("birthDate")));
                chkSharedPhone.setSelected(false);
                if (!selectedProfile.optBoolean("hasAccount")) {
                    UiTheme.showInfo(StaffCreateBookingPanel.this, "Hồ sơ chưa có tài khoản; có thể đề nghị bệnh nhân đăng ký bằng OTP.");
                }
            }

            @Override public void onError(String message) { UiTheme.showError(StaffCreateBookingPanel.this, message); }
        });
    }

    private void submit() {
        String name = txtName.getText().trim();
        String phone = txtPhone.getText().trim();
        String birth = txtBirthDate.getText().trim();
        if (name.isEmpty() || phone.isEmpty()) {
            UiTheme.showError(this, "Vui lòng nhập họ tên và số điện thoại bệnh nhân!");
            return;
        }
        Doctor doc = currentDoctor();
        int svcIdx = cboService.getSelectedIndex();
        if (doc == null || selectedSlot == null || svcIdx < 0 || svcIdx >= services.size()) {
            UiTheme.showError(this, "Vui lòng chọn bác sĩ, dịch vụ và 1 khung giờ trống!");
            return;
        }
        JSONObject data = new JSONObject();
        data.put("patientName", name);
        data.put("patientPhone", phone);
        data.put("patientBirthDate", DateTimeUtils.toApiDate(birth));
        data.put("sharedPhoneVerified", chkSharedPhone.isSelected());
        if (selectedProfile != null && selectedProfile.optString("phone").equals(phone)
                && selectedProfile.optString("fullName").equals(name)
                && selectedProfile.optString("birthDate").equals(DateTimeUtils.toApiDate(birth))) {
            data.put("patientId", selectedProfile.optInt("id"));
        }
        data.put("doctorId", doc.getId());
        if (selectedSlot.getAssignmentId() > 0) data.put("assignmentId", selectedSlot.getAssignmentId());
        data.put("serviceId", services.get(svcIdx).optInt("id"));
        data.put("specialtyId", doc.getSpecialtyId());
        data.put("appointmentDate", DateTimeUtils.toApiDate(txtDate.getText()));
        data.put("timeSlot", selectedSlot.getSlotTime());
        String sym = txtSymptoms.getText().trim();
        data.put("symptoms", sym.isEmpty() ? "Đặt lịch tại quầy" : sym);
        data.put("appointmentType", "Đặt lịch tại quầy");

        btnSubmit.setEnabled(false);
        TcpClient.sendRequest("APPOINTMENT_CREATE", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                UiTheme.showInfo(StaffCreateBookingPanel.this,
                        "Đã tạo lịch hẹn thành công!\nMã lịch hẹn: " + response.optString("appointmentCode"));
                txtName.setText("");
                txtPhone.setText("");
                txtBirthDate.setText("");
                txtSymptoms.setText("");
                selectedProfile = null;
                loadSlots();
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(StaffCreateBookingPanel.this, message);
                loadSlots();
            }
        });
    }
}
