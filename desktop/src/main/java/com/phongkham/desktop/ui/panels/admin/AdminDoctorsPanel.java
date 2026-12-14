package com.phongkham.desktop.ui.panels.admin;

import com.phongkham.desktop.models.Doctor;
import com.phongkham.desktop.models.Specialty;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

public class AdminDoctorsPanel extends JPanel implements Refreshable {
    private final List<Doctor> doctors = new ArrayList<>();
    private final List<Specialty> specialties = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Họ tên", "Chuyên khoa", "Học vị", "Kinh nghiệm", "Giá khám", "Lịch trực"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public AdminDoctorsPanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel actions = UiTheme.wrapBar();
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        JButton btnAdd = UiTheme.successButton("+ Thêm bác sĩ");
        JButton btnEdit = UiTheme.primaryButton("Sửa bác sĩ");
        JButton btnDel = UiTheme.dangerButton("Xóa bác sĩ");
        actions.add(btnRefresh);
        actions.add(btnAdd);
        actions.add(btnEdit);
        actions.add(btnDel);
        add(UiTheme.pageHeader("Quản lý bác sĩ trực thuộc", actions), BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnRefresh.addActionListener(e -> refreshData());
        btnAdd.addActionListener(e -> openDoctorDialog(null));
        btnEdit.addActionListener(e -> {
            Doctor d = selected();
            if (d == null) { UiTheme.showError(this, "Vui lòng chọn một bác sĩ."); return; }
            openDoctorDialog(d);
        });
        btnDel.addActionListener(e -> deleteSelected());
    }

    @Override
    public void refreshData() {
        ClinicSocketService.listSpecialties(new ClinicSocketService.CatalogCallback<>() {
            @Override public void onLoaded(List<Specialty> rows) {
                specialties.clear();
                specialties.addAll(rows);
            }
            @Override public void onError(String message) {}
        });
        ClinicSocketService.listDoctors(new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<Doctor> rows) {
                doctors.clear();
                doctors.addAll(rows);
                model.setRowCount(0);
                for (Doctor d : doctors) {
                    model.addRow(new Object[]{
                            d.getId(), d.getFullName(), d.getSpecialtyName(), d.getDegree(),
                            d.getExperienceYears() + " năm", DateTimeUtils.formatCurrency(d.getConsultationFee()),
                            d.getWorkingDays()
                    });
                }
            }

            @Override public void onError(String message) { UiTheme.showError(AdminDoctorsPanel.this, message); }
        });
    }

    private Doctor selected() {
        int r = table.getSelectedRow();
        return (r >= 0 && r < doctors.size()) ? doctors.get(r) : null;
    }

    private void openDoctorDialog(Doctor existing) {
        if (specialties.isEmpty()) {
            UiTheme.showError(this, "Chưa tải được danh sách chuyên khoa.");
            return;
        }
        JTextField txtName = UiTheme.textField(20);
        JComboBox<String> cboSpec = UiTheme.comboBox(specialties.stream().map(Specialty::getName).toArray(String[]::new));
        JTextField txtDegree = UiTheme.textField(18);
        JTextField txtExp = UiTheme.textField(8);
        JTextField txtFee = UiTheme.textField(12);
        JTextField txtBio = UiTheme.textField(22);

        if (existing != null) {
            txtName.setText(existing.getFullName());
            txtDegree.setText(existing.getDegree());
            txtExp.setText(String.valueOf(existing.getExperienceYears()));
            txtFee.setText(String.valueOf((int) existing.getConsultationFee()));
            txtBio.setText(existing.getBio());
            for (int i = 0; i < specialties.size(); i++) {
                if (specialties.get(i).getId() == existing.getSpecialtyId()) {
                    cboSpec.setSelectedIndex(i);
                    break;
                }
            }
        } else {
            txtExp.setText("5");
            txtFee.setText("200000");
        }

        JPanel p = new JPanel(new GridLayout(6, 2, 8, 6));
        p.add(new JLabel("Họ và tên:")); p.add(txtName);
        p.add(new JLabel("Chuyên khoa:")); p.add(cboSpec);
        p.add(new JLabel("Học vị / Chức danh:")); p.add(txtDegree);
        p.add(new JLabel("Số năm kinh nghiệm:")); p.add(txtExp);
        p.add(new JLabel("Giá khám (VNĐ):")); p.add(txtFee);
        p.add(new JLabel("Giới thiệu:")); p.add(txtBio);

        if (JOptionPane.showConfirmDialog(this, p, existing == null ? "Thêm bác sĩ mới" : "Sửa thông tin bác sĩ",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;

        String name = txtName.getText().trim();
        if (name.isEmpty()) {
            UiTheme.showError(this, "Họ tên bác sĩ không được để trống!");
            return;
        }
        int exp = 5;
        try { exp = Integer.parseInt(txtExp.getText().trim()); } catch (Exception ignored) {}
        double fee = 200000;
        try { fee = Double.parseDouble(txtFee.getText().trim()); } catch (Exception ignored) {}

        JSONObject req = new JSONObject();
        if (existing != null) req.put("id", existing.getId());
        req.put("fullName", name);
        req.put("specialtyId", specialties.get(cboSpec.getSelectedIndex()).getId());
        req.put("degree", txtDegree.getText().trim());
        req.put("experienceYears", exp);
        req.put("consultationFee", fee);
        req.put("bio", txtBio.getText().trim());

        TcpClient.sendRequest("DOCTOR_SAVE", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(AdminDoctorsPanel.this, existing == null ? "Đã thêm bác sĩ!" : "Đã cập nhật bác sĩ!");
                refreshData();
            }
            @Override public void onError(String message) { UiTheme.showError(AdminDoctorsPanel.this, message); }
        });
    }

    private void deleteSelected() {
        Doctor d = selected();
        if (d == null) { UiTheme.showError(this, "Vui lòng chọn một bác sĩ."); return; }
        if (!UiTheme.confirm(this, "Xóa bác sĩ", "Xóa bác sĩ " + d.getFullName() + " khỏi danh sách?")) return;
        JSONObject req = new JSONObject();
        req.put("id", d.getId());
        TcpClient.sendRequest("DOCTOR_DELETE", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(AdminDoctorsPanel.this, "Đã xóa bác sĩ thành công!");
                refreshData();
            }
            @Override public void onError(String message) { UiTheme.showError(AdminDoctorsPanel.this, message); }
        });
    }
}
