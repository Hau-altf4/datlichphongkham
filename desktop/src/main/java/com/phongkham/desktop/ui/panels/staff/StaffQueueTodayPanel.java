package com.phongkham.desktop.ui.panels.staff;

import com.phongkham.desktop.models.Appointment;
import com.phongkham.desktop.models.Doctor;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

public class StaffQueueTodayPanel extends JPanel implements Refreshable {
    private final JComboBox<String> cboDoctor = new JComboBox<>();
    private final JLabel lblCount = new JLabel("Hàng chờ hôm nay: 0 bệnh nhân");
    private final List<Doctor> doctors = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"STT", "Mã", "Bệnh nhân", "SĐT", "Bác sĩ", "Phòng", "Khung giờ", "Trạng thái"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private boolean updatingDoctors;

    public StaffQueueTodayPanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel controls = UiTheme.wrapBar();
        controls.add(new JLabel("Lọc bác sĩ:"));
        controls.add(cboDoctor);
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        controls.add(btnRefresh);
        controls.add(lblCount);
        JPanel top = UiTheme.pageHeader("Hàng chờ khám hôm nay", controls);

        add(top, BorderLayout.NORTH);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        cboDoctor.addActionListener(e -> {
            if (!updatingDoctors) loadQueue();
        });
        btnRefresh.addActionListener(e -> refreshData());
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
                cboDoctor.addItem("--- Tất cả bác sĩ hôm nay ---");
                for (Doctor d : doctors) cboDoctor.addItem(d.getFullName() + " (" + d.getSpecialtyName() + ")");
                updatingDoctors = false;
                loadQueue();
            }

            @Override public void onError(String message) { loadQueue(); }
        });
    }

    private void loadQueue() {
        int idx = cboDoctor.getSelectedIndex();
        Integer doctorId = (idx > 0 && idx - 1 < doctors.size()) ? doctors.get(idx - 1).getId() : null;
        ClinicSocketService.listAppointments("GET_ALL_APPOINTMENTS", DateTimeUtils.getToday(),
                new ClinicSocketService.ListCallback() {
                    @Override
                    public void onLoaded(List<Appointment> rows) {
                        model.setRowCount(0);
                        int count = 0;
                        for (Appointment a : rows) {
                            boolean checkedIn = a.getQueueNumber() > 0
                                    || Appointment.STATUS_ARRIVED.equals(a.getStatus())
                                    || Appointment.STATUS_IN_PROGRESS.equals(a.getStatus());
                            if (!checkedIn) continue;
                            if (doctorId != null && a.getDoctorId() != doctorId) continue;
                            count++;
                            model.addRow(new Object[]{
                                    "#" + a.getQueueNumber(),
                                    a.getAppointmentCode(),
                                    a.getPatientName(),
                                    a.getPatientPhone(),
                                    a.getDoctorName(),
                                    a.getRoomCode(),
                                    a.getTimeSlot(),
                                    DateTimeUtils.getStatusVietnamese(a.getStatus())
                            });
                        }
                        lblCount.setText("Hàng chờ hôm nay: " + count + " bệnh nhân");
                    }

                    @Override public void onError(String message) { UiTheme.showError(StaffQueueTodayPanel.this, message); }
                });
    }
}
