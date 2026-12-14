package com.phongkham.desktop.ui.panels.patient;

import com.phongkham.desktop.models.Doctor;
import com.phongkham.desktop.models.Specialty;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

public class PatientHomePanel extends JPanel implements Refreshable {
    private final IntConsumer onBookWithDoctor;
    private final List<Specialty> specialties = new ArrayList<>();
    private final List<Doctor> allDoctors = new ArrayList<>();
    private final List<Doctor> filteredDoctors = new ArrayList<>();

    private final JTextField txtSearch = UiTheme.textField(20);
    private final JComboBox<String> cboSpecialty = new JComboBox<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Bác sĩ", "Chuyên khoa", "Học vị", "Kinh nghiệm", "Phí khám", "Đánh giá", "Lịch trực"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private boolean updatingCombo = false;

    public PatientHomePanel(IntConsumer onBookWithDoctor) {
        this.onBookWithDoctor = onBookWithDoctor;
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel filterBar = UiTheme.wrapBar();
        filterBar.add(new JLabel("Tìm tên/chuyên khoa:"));
        filterBar.add(txtSearch);
        filterBar.add(new JLabel("Chuyên khoa:"));
        filterBar.add(cboSpecialty);
        JButton btnReset = UiTheme.secondaryButton("Xóa lọc");
        JButton btnDetail = UiTheme.secondaryButton("Xem chi tiết BS");
        JButton btnBook = UiTheme.primaryButton("Đặt lịch với BS này");
        filterBar.add(btnReset);
        filterBar.add(btnDetail);
        filterBar.add(btnBook);
        JPanel top = UiTheme.pageHeader("Tìm kiếm Bác sĩ & Chuyên khoa Cơ Xương Khớp", filterBar);

        add(top, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
        cboSpecialty.addActionListener(e -> {
            if (!updatingCombo) applyFilter();
        });
        btnReset.addActionListener(e -> {
            txtSearch.setText("");
            if (cboSpecialty.getItemCount() > 0) cboSpecialty.setSelectedIndex(0);
            applyFilter();
        });
        btnDetail.addActionListener(e -> showSelectedDoctorDetail());
        btnBook.addActionListener(e -> {
            Doctor doc = selectedDoctor();
            if (doc == null) {
                UiTheme.showError(this, "Vui lòng chọn một bác sĩ trong danh sách.");
                return;
            }
            onBookWithDoctor.accept(doc.getId());
        });
    }

    @Override
    public void refreshData() {
        ClinicSocketService.listSpecialties(new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<Specialty> rows) {
                specialties.clear();
                specialties.addAll(rows);
                updatingCombo = true;
                cboSpecialty.removeAllItems();
                cboSpecialty.addItem("--- Tất cả chuyên khoa ---");
                for (Specialty s : specialties) cboSpecialty.addItem(s.getName());
                updatingCombo = false;
                loadDoctors();
            }

            @Override
            public void onError(String message) {
                loadDoctors();
            }
        });
    }

    private void loadDoctors() {
        ClinicSocketService.listDoctors(new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<Doctor> rows) {
                allDoctors.clear();
                allDoctors.addAll(rows);
                applyFilter();
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(PatientHomePanel.this, message);
            }
        });
    }

    private void applyFilter() {
        String kw = txtSearch.getText().trim().toLowerCase(Locale.ROOT);
        int specIdx = cboSpecialty.getSelectedIndex();
        Integer specId = (specIdx > 0 && specIdx - 1 < specialties.size())
                ? specialties.get(specIdx - 1).getId() : null;

        filteredDoctors.clear();
        model.setRowCount(0);
        for (Doctor d : allDoctors) {
            if (specId != null && d.getSpecialtyId() != specId) continue;
            if (!kw.isEmpty() && !d.getFullName().toLowerCase(Locale.ROOT).contains(kw)
                    && !d.getSpecialtyName().toLowerCase(Locale.ROOT).contains(kw)) continue;
            filteredDoctors.add(d);
            model.addRow(new Object[]{
                    d.getId(),
                    d.getFullName(),
                    d.getSpecialtyName(),
                    d.getDegree(),
                    d.getExperienceYears() + " năm",
                    DateTimeUtils.formatCurrency(d.getConsultationFee()),
                    String.format(Locale.ROOT, "%.1f ★", d.getRating()),
                    d.getWorkingDays()
            });
        }
    }

    private Doctor selectedDoctor() {
        int r = table.getSelectedRow();
        return (r >= 0 && r < filteredDoctors.size()) ? filteredDoctors.get(r) : null;
    }

    private void showSelectedDoctorDetail() {
        Doctor d = selectedDoctor();
        if (d == null) {
            UiTheme.showError(this, "Vui lòng chọn một bác sĩ.");
            return;
        }
        String info = "Bác sĩ: " + d.getFullName() + "\n"
                + "Chuyên khoa: " + d.getSpecialtyName() + " (" + d.getDegree() + ")\n"
                + "Kinh nghiệm: " + d.getExperienceYears() + " năm\n"
                + "Đánh giá: " + String.format(Locale.ROOT, "%.1f", d.getRating()) + " ★\n"
                + "Phí khám: " + DateTimeUtils.formatCurrency(d.getConsultationFee()) + "\n"
                + "Lịch trực: " + d.getWorkingDays() + "\n\n"
                + "Giới thiệu:\n" + d.getBio();
        int choice = JOptionPane.showOptionDialog(this, info, "Thông tin bác sĩ",
                JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE, null,
                new String[]{"Đặt lịch với bác sĩ này", "Đóng"}, "Đóng");
        if (choice == 0) {
            onBookWithDoctor.accept(d.getId());
        }
    }
}
