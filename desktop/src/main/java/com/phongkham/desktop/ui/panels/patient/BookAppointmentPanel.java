package com.phongkham.desktop.ui.panels.patient;

import com.phongkham.desktop.models.Appointment;
import com.phongkham.desktop.models.Doctor;
import com.phongkham.desktop.models.Specialty;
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
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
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

public class BookAppointmentPanel extends JPanel implements Refreshable {
    private final Runnable onBookedNavigate;

    private final JLabel lblHeader = UiTheme.sectionTitle("Đặt lịch khám mới");
    private final JComboBox<String> cboSpecialty = new JComboBox<>();
    private final JComboBox<String> cboDoctor = new JComboBox<>();
    private final JComboBox<String> cboService = new JComboBox<>();
    private final JLabel lblDoctorInfo = new JLabel(" ");
    private final JTextField txtDate = UiTheme.textField(12);
    private final JRadioButton rbFirstVisit = new JRadioButton("Khám lần đầu", true);
    private final JRadioButton rbFollowUp = new JRadioButton("Tái khám theo kế hoạch");
    private final JComboBox<String> cboFollowUpPlans = new JComboBox<>();
    private final JTextArea txtSymptoms = new JTextArea(3, 30);
    private final JPanel slotsGrid = new JPanel(new GridLayout(0, 4, 8, 8));
    private final JButton btnSubmit = UiTheme.successButton("Xác nhận đặt lịch");

    private final List<Specialty> specialties = new ArrayList<>();
    private final List<Doctor> doctors = new ArrayList<>();
    private final List<JSONObject> services = new ArrayList<>();
    private final List<JSONObject> followUpPlans = new ArrayList<>();
    private final List<TimeSlot> availableSlots = new ArrayList<>();

    private TimeSlot selectedSlot;
    private int preSelectedDoctorId = -1;
    private Appointment rescheduleAppointment;
    private int followUpPlanId = 0;
    private int followUpPatientId = 0;
    private boolean updatingSpecialties;
    private boolean updatingDoctors;
    private int doctorQuerySeq;
    private int slotQuerySeq;

    public BookAppointmentPanel(Runnable onBookedNavigate) {
        this.onBookedNavigate = onBookedNavigate;
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        txtDate.setText(DateTimeUtils.getTodayDisplay());
        txtSymptoms.setLineWrap(true);
        txtSymptoms.setWrapStyleWord(true);
        txtSymptoms.setFont(UiTheme.FONT_BODY);

        ButtonGroup bg = new ButtonGroup();
        bg.add(rbFirstVisit);
        bg.add(rbFollowUp);

        JPanel card = UiTheme.cardPanel();
        card.setLayout(new BorderLayout(10, 12));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        int r = 0;
        addRow(form, gbc, r++, "Chuyên khoa:", cboSpecialty);
        addRow(form, gbc, r++, "Bác sĩ:", cboDoctor);
        addRow(form, gbc, r++, "Thông tin BS:", lblDoctorInfo);
        addRow(form, gbc, r++, "Dịch vụ khám:", cboService);

        JPanel dateRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        dateRow.setOpaque(false);
        dateRow.add(txtDate);
        JButton btnLoadSlots = UiTheme.primaryButton("Tải khung giờ trống");
        dateRow.add(btnLoadSlots);
        addRow(form, gbc, r++, "Ngày khám (dd/MM/yyyy):", dateRow);

        JPanel typeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        typeRow.setOpaque(false);
        rbFirstVisit.setOpaque(false);
        rbFollowUp.setOpaque(false);
        typeRow.add(rbFirstVisit);
        typeRow.add(rbFollowUp);
        typeRow.add(cboFollowUpPlans);
        cboFollowUpPlans.setVisible(false);
        addRow(form, gbc, r++, "Loại lịch khám:", typeRow);

        gbc.gridx = 0; gbc.gridy = r; gbc.weightx = 0.2;
        form.add(new JLabel("Triệu chứng / Lý do:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.8;
        form.add(new JScrollPane(txtSymptoms), gbc);

        JPanel slotsWrap = new JPanel(new BorderLayout(6, 6));
        slotsWrap.setOpaque(false);
        slotsWrap.setBorder(BorderFactory.createTitledBorder("Chọn khung giờ khám còn trống"));
        slotsGrid.setBackground(Color.WHITE);
        JScrollPane slotScroll = new JScrollPane(slotsGrid);
        slotScroll.setBorder(BorderFactory.createEmptyBorder());
        slotsWrap.add(slotScroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bottom.setOpaque(false);
        JButton btnReset = UiTheme.secondaryButton("Làm mới chế độ đặt mới");
        bottom.add(btnReset);
        bottom.add(btnSubmit);

        card.add(form, BorderLayout.NORTH);
        card.add(slotsWrap, BorderLayout.CENTER);
        card.add(bottom, BorderLayout.SOUTH);

        add(lblHeader, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);

        cboSpecialty.addActionListener(e -> {
            if (!updatingSpecialties) {
                int idx = cboSpecialty.getSelectedIndex();
                loadDoctors(idx <= 0 ? null : specialties.get(idx - 1).getId());
            }
        });
        cboDoctor.addActionListener(e -> {
            if (!updatingDoctors) onDoctorSelected();
        });
        btnLoadSlots.addActionListener(e -> loadTimeSlots());
        txtDate.addActionListener(e -> loadTimeSlots());
        rbFirstVisit.addActionListener(e -> cboFollowUpPlans.setVisible(false));
        rbFollowUp.addActionListener(e -> {
            cboFollowUpPlans.setVisible(true);
            loadFollowUpPlans();
        });
        btnReset.addActionListener(e -> resetToNewBooking(-1));
        btnSubmit.addActionListener(e -> submitBooking());
    }

    private void addRow(JPanel p, GridBagConstraints gbc, int row, String label, java.awt.Component comp) {
        gbc.gridx = 0; gbc.gridy = row; gbc.weightx = 0.2;
        p.add(new JLabel(label), gbc);
        gbc.gridx = 1; gbc.weightx = 0.8;
        p.add(comp, gbc);
    }

    public void resetToNewBooking(int doctorId) {
        this.rescheduleAppointment = null;
        this.followUpPlanId = 0;
        this.followUpPatientId = 0;
        this.preSelectedDoctorId = doctorId;
        lblHeader.setText("Đặt lịch khám mới");
        btnSubmit.setText("Xác nhận đặt lịch");
        rbFirstVisit.setVisible(true);
        rbFollowUp.setVisible(true);
        rbFirstVisit.setSelected(true);
        cboFollowUpPlans.setVisible(false);
        txtSymptoms.setText("");
        refreshData();
    }

    public void startReschedule(Appointment appt) {
        this.rescheduleAppointment = appt;
        this.followUpPlanId = 0;
        this.followUpPatientId = 0;
        this.preSelectedDoctorId = appt.getDoctorId();
        lblHeader.setText("Đổi lịch hẹn " + appt.getAppointmentCode());
        btnSubmit.setText("Xác nhận đổi lịch");
        rbFirstVisit.setVisible(false);
        rbFollowUp.setVisible(false);
        cboFollowUpPlans.setVisible(false);
        txtSymptoms.setText("");
        refreshData();
    }

    public void startStaffFollowUp(int planId, int patientId, int doctorId) {
        this.rescheduleAppointment = null;
        this.followUpPlanId = planId;
        this.followUpPatientId = patientId;
        this.preSelectedDoctorId = doctorId;
        lblHeader.setText("Đặt lịch tái khám cho kế hoạch #" + planId);
        btnSubmit.setText("Đặt lịch tái khám");
        rbFirstVisit.setVisible(false);
        rbFollowUp.setVisible(false);
        cboFollowUpPlans.setVisible(false);
        refreshData();
    }

    @Override
    public void refreshData() {
        ClinicSocketService.listSpecialties(new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<Specialty> rows) {
                specialties.clear();
                specialties.addAll(rows);
                updatingSpecialties = true;
                cboSpecialty.removeAllItems();
                cboSpecialty.addItem("--- Tất cả chuyên khoa ---");
                for (Specialty s : specialties) cboSpecialty.addItem(s.getName());
                updatingSpecialties = false;
                loadDoctors(null);
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(BookAppointmentPanel.this, message);
            }
        });
    }

    private void loadDoctors(Integer specialtyId) {
        int q = ++doctorQuerySeq;
        ClinicSocketService.listDoctors("", specialtyId == null ? 0 : specialtyId, new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<Doctor> rows) {
                if (q != doctorQuerySeq) return;
                doctors.clear();
                doctors.addAll(rows);
                updatingDoctors = true;
                cboDoctor.removeAllItems();
                int selIdx = 0;
                for (int i = 0; i < doctors.size(); i++) {
                    Doctor d = doctors.get(i);
                    cboDoctor.addItem(d.getFullName() + " (" + d.getSpecialtyName() + ")");
                    if (d.getId() == preSelectedDoctorId) selIdx = i;
                }
                if (!doctors.isEmpty()) cboDoctor.setSelectedIndex(selIdx);
                updatingDoctors = false;
                onDoctorSelected();
            }

            @Override
            public void onError(String message) {
                if (q == doctorQuerySeq) UiTheme.showError(BookAppointmentPanel.this, message);
            }
        });
    }

    private Doctor currentDoctor() {
        int idx = cboDoctor.getSelectedIndex();
        return (idx >= 0 && idx < doctors.size()) ? doctors.get(idx) : null;
    }

    private void onDoctorSelected() {
        Doctor doc = currentDoctor();
        if (doc == null) {
            lblDoctorInfo.setText("Chưa chọn bác sĩ");
            cboService.removeAllItems();
            slotsGrid.removeAll();
            slotsGrid.revalidate();
            slotsGrid.repaint();
            return;
        }
        lblDoctorInfo.setText("Phí khám: " + DateTimeUtils.formatCurrency(doc.getConsultationFee())
                + " · Lịch: " + doc.getWorkingDays());
        loadConsultationServices(doc);
        loadTimeSlots();
    }

    private void loadConsultationServices(Doctor doc) {
        services.clear();
        cboService.removeAllItems();
        ClinicSocketService.consultationServices(doc.getSpecialtyId(), new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<JSONObject> rows) {
                Doctor now = currentDoctor();
                if (now == null || now.getId() != doc.getId()) return;
                services.clear();
                services.addAll(rows);
                cboService.removeAllItems();
                for (JSONObject item : rows) {
                    cboService.addItem(item.optString("name") + " · " + DateTimeUtils.formatCurrency(item.optLong("fee")));
                }
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(BookAppointmentPanel.this, message);
            }
        });
    }

    private void loadFollowUpPlans() {
        TcpClient.sendRequest("FOLLOW_UP_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                followUpPlans.clear();
                cboFollowUpPlans.removeAllItems();
                cboFollowUpPlans.addItem("-- Chọn kế hoạch tái khám --");
                JSONArray rows = response.optJSONArray("data");
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject plan = rows.optJSONObject(i);
                    if (plan == null || "BOOKED".equals(plan.optString("status"))) continue;
                    followUpPlans.add(plan);
                    cboFollowUpPlans.addItem("Hẹn tái khám ngày " + plan.optString("dueDate"));
                }
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(BookAppointmentPanel.this, message);
            }
        });
    }

    private void loadTimeSlots() {
        int q = ++slotQuerySeq;
        selectedSlot = null;
        btnSubmit.setEnabled(false);
        slotsGrid.removeAll();
        availableSlots.clear();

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
                ButtonGroup slotGroup = new ButtonGroup();
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject row = rows.optJSONObject(i);
                    if (row == null || !row.optBoolean("isAvailable")) continue;
                    TimeSlot ts = new TimeSlot(row.optInt("id"), doc.getId(), row.optInt("assignmentId"),
                            date, row.optString("slotTime"), row.optInt("maxPatients"), row.optInt("bookedPatients"));
                    availableSlots.add(ts);
                    JToggleButton tb = new JToggleButton(ts.getSlotTime() + " (" + ts.getBookedPatients() + "/" + ts.getMaxPatients() + ")");
                    tb.setFont(UiTheme.FONT_SMALL);
                    tb.addActionListener(e -> {
                        selectedSlot = ts;
                        btnSubmit.setEnabled(true);
                    });
                    slotGroup.add(tb);
                    slotsGrid.add(tb);
                }
                if (availableSlots.isEmpty()) {
                    slotsGrid.add(new JLabel("Không có khung giờ còn chỗ trong ngày " + date));
                }
                slotsGrid.revalidate();
                slotsGrid.repaint();
            }

            @Override
            public void onError(String message) {
                if (q == slotQuerySeq) UiTheme.showError(BookAppointmentPanel.this, message);
            }
        });
    }

    private void submitBooking() {
        Doctor doc = currentDoctor();
        if (doc == null || selectedSlot == null) {
            UiTheme.showError(this, "Vui lòng chọn bác sĩ và 1 khung giờ trống!");
            return;
        }
        String symptoms = txtSymptoms.getText().trim();
        if (symptoms.isEmpty()) {
            UiTheme.showError(this, rescheduleAppointment == null ? "Vui lòng nhập triệu chứng/lý do khám!" : "Vui lòng nhập lý do đổi lịch!");
            return;
        }
        int svcIdx = cboService.getSelectedIndex();
        if (svcIdx < 0 || svcIdx >= services.size()) {
            UiTheme.showError(this, "Vui lòng chọn dịch vụ khám phù hợp.");
            return;
        }

        JSONObject data = new JSONObject();
        data.put("doctorId", doc.getId());
        if (selectedSlot.getAssignmentId() > 0) data.put("assignmentId", selectedSlot.getAssignmentId());
        data.put("serviceId", services.get(svcIdx).optInt("id"));
        data.put("specialtyId", doc.getSpecialtyId());
        data.put("appointmentDate", DateTimeUtils.toApiDate(txtDate.getText()));
        data.put("timeSlot", selectedSlot.getSlotTime());
        data.put("symptoms", symptoms);
        if (rescheduleAppointment != null) {
            data.put("appointmentId", rescheduleAppointment.getId());
            data.put("reason", symptoms);
        }
        boolean followUp = followUpPlanId > 0 || rbFollowUp.isSelected();
        data.put("appointmentType", followUp ? "Tái khám" : "Khám lần đầu");
        if (followUp) {
            int planIdx = cboFollowUpPlans.getSelectedIndex();
            int chosenPlanId = followUpPlanId > 0 ? followUpPlanId
                    : (planIdx > 0 && planIdx - 1 < followUpPlans.size() ? followUpPlans.get(planIdx - 1).optInt("id") : 0);
            data.put("followUpPlanId", chosenPlanId);
        }
        if (followUpPatientId > 0) data.put("patientId", followUpPatientId);

        btnSubmit.setEnabled(false);
        String action = rescheduleAppointment == null ? "APPOINTMENT_CREATE" : "APPOINTMENT_RESCHEDULE";
        TcpClient.sendRequest(action, data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                String code = response.optString("appointmentCode");
                UiTheme.showInfo(BookAppointmentPanel.this,
                        (rescheduleAppointment == null ? "Đã đặt lịch khám thành công!\n" : "Đã đổi lịch khám thành công!\n")
                                + "Mã lịch hẹn: " + code + "\nBác sĩ: " + doc.getFullName()
                                + "\nNgày: " + DateTimeUtils.formatDate(txtDate.getText().trim()) + " · " + selectedSlot.getSlotTime());
                resetToNewBooking(-1);
                if (onBookedNavigate != null) onBookedNavigate.run();
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(BookAppointmentPanel.this, message);
                loadTimeSlots();
            }
        });
    }
}
