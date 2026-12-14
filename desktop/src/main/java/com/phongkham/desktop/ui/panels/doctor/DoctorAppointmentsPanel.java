package com.phongkham.desktop.ui.panels.doctor;

import com.phongkham.desktop.models.Appointment;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.util.ArrayList;
import java.util.List;

public class DoctorAppointmentsPanel extends JPanel implements Refreshable {
    private final JTextField txtDate = UiTheme.textField(10);
    private final List<Appointment> appointments = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã", "STT", "Bệnh nhân", "SĐT", "Khung giờ", "Phòng", "Trạng thái", "Triệu chứng"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public DoctorAppointmentsPanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        txtDate.setText(DateTimeUtils.getTodayDisplay());

        JPanel controls = UiTheme.wrapBar();
        controls.add(new JLabel("Ngày (dd/MM/yyyy):"));
        controls.add(txtDate);
        JButton btnLoad = UiTheme.secondaryButton("Tải danh sách");
        JButton btnExam = UiTheme.primaryButton("Khám / Xem hồ sơ");
        JButton btnNoShow = UiTheme.dangerButton("Báo vắng");
        controls.add(btnLoad);
        controls.add(btnExam);
        controls.add(btnNoShow);
        JPanel top = UiTheme.pageHeader("Danh sách ca khám của Bác sĩ", controls);

        add(top, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnLoad.addActionListener(e -> refreshData());
        txtDate.addActionListener(e -> refreshData());
        btnExam.addActionListener(e -> openExam());
        btnNoShow.addActionListener(e -> markNoShow());
    }

    @Override
    public void refreshData() {
        String date = DateTimeUtils.toApiDate(txtDate.getText());
        ClinicSocketService.listAppointments("GET_DOCTOR_APPOINTMENTS", date, new ClinicSocketService.ListCallback() {
            @Override
            public void onLoaded(List<Appointment> rows) {
                appointments.clear();
                appointments.addAll(rows);
                model.setRowCount(0);
                for (Appointment a : appointments) {
                    model.addRow(new Object[]{
                            a.getAppointmentCode(),
                            a.getQueueNumber() > 0 ? ("#" + a.getQueueNumber()) : "-",
                            a.getPatientName(),
                            a.getPatientPhone(),
                            a.getTimeSlot(),
                            a.getRoomCode(),
                            DateTimeUtils.getStatusVietnamese(a.getStatus()),
                            a.getSymptoms()
                    });
                }
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(DoctorAppointmentsPanel.this, message);
            }
        });
    }

    private Appointment selected() {
        int r = table.getSelectedRow();
        return (r >= 0 && r < appointments.size()) ? appointments.get(r) : null;
    }

    private void openExam() {
        Appointment a = selected();
        if (a == null) {
            UiTheme.showError(this, "Vui lòng chọn một bệnh nhân.");
            return;
        }
        String st = a.getStatus();
        if (Appointment.STATUS_COMPLETED.equals(st) || Appointment.STATUS_IN_PROGRESS.equals(st)) {
            showExamDialog(a);
        } else if (Appointment.STATUS_ARRIVED.equals(st)) {
            updateStatus(a, Appointment.STATUS_IN_PROGRESS, () -> showExamDialog(a));
        } else {
            UiTheme.showError(this, "Lịch hẹn chưa tiếp nhận nên chưa thể khám.");
        }
    }

    private void showExamDialog(Appointment a) {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        DoctorExamineDialog dlg = new DoctorExamineDialog(owner, a, this::refreshData);
        dlg.setVisible(true);
    }

    private void markNoShow() {
        Appointment a = selected();
        if (a == null) {
            UiTheme.showError(this, "Vui lòng chọn một bệnh nhân.");
            return;
        }
        if (!Appointment.STATUS_ARRIVED.equals(a.getStatus())) {
            UiTheme.showError(this, "Chỉ báo vắng cho lịch ở trạng thái Đã tiếp nhận.");
            return;
        }
        if (!UiTheme.confirm(this, "Báo vắng", "Xác nhận bệnh nhân " + a.getPatientName() + " vắng mặt?")) return;
        updateStatus(a, Appointment.STATUS_NO_SHOW, this::refreshData);
    }

    private void updateStatus(Appointment a, String status, Runnable onDone) {
        ClinicSocketService.appointmentAction("APPOINTMENT_UPDATE_STATUS", a.getId(), "status", status,
                new TcpClient.ResponseCallback() {
                    @Override public void onSuccess(JSONObject response) { onDone.run(); }
                    @Override public void onError(String message) { UiTheme.showError(DoctorAppointmentsPanel.this, message); }
                });
    }
}
