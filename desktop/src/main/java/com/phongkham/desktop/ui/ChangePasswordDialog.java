package com.phongkham.desktop.ui;

import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.utils.SessionManager;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

public class ChangePasswordDialog extends JDialog {
    private final SessionManager sessionManager;
    private final Runnable onPasswordChanged;
    private final JPasswordField txtCurrent = UiTheme.passwordField(22);
    private final JPasswordField txtNew = UiTheme.passwordField(22);
    private final JPasswordField txtConfirm = UiTheme.passwordField(22);
    private final JButton btnSave = UiTheme.primaryButton("Lưu mật khẩu");

    public ChangePasswordDialog(Frame owner, SessionManager sessionManager, boolean forced, Runnable onPasswordChanged) {
        super(owner, forced ? "Đổi mật khẩu ban đầu (Bắt buộc)" : "Đổi mật khẩu", true);
        this.sessionManager = sessionManager;
        this.onPasswordChanged = onPasswordChanged;

        setSize(440, 290);
        setLocationRelativeTo(owner);
        setDefaultCloseOperation(forced ? DO_NOTHING_ON_CLOSE : DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(10, 12));
        root.setBorder(new EmptyBorder(16, 18, 16, 18));
        root.setBackground(UiTheme.BG_CARD);

        JLabel title = UiTheme.subTitle(forced
                ? "Tài khoản cần đổi mật khẩu ban đầu trước khi sử dụng."
                : "Nhập mật khẩu hiện tại và mật khẩu mới (8–128 ký tự).");
        root.add(title, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0;
        form.add(new JLabel("Mật khẩu hiện tại:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        form.add(txtCurrent, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0;
        form.add(new JLabel("Mật khẩu mới:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        form.add(txtNew, gbc);

        gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0;
        form.add(new JLabel("Xác nhận mật khẩu:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        form.add(txtConfirm, gbc);

        root.add(form, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        if (!forced) {
            JButton btnCancel = UiTheme.secondaryButton("Hủy");
            btnCancel.addActionListener(e -> dispose());
            actions.add(btnCancel);
        }
        btnSave.addActionListener(e -> submit());
        actions.add(btnSave);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private void submit() {
        String current = new String(txtCurrent.getPassword());
        String next = new String(txtNew.getPassword());
        String confirm = new String(txtConfirm.getPassword());
        if (current.isEmpty() || next.isEmpty() || confirm.isEmpty()) {
            UiTheme.showError(this, "Vui lòng nhập đầy đủ các trường!");
            return;
        }
        if (next.length() < 8 || next.length() > 128) {
            UiTheme.showError(this, "Mật khẩu mới phải có từ 8 đến 128 ký tự.");
            return;
        }
        if (!next.equals(confirm)) {
            UiTheme.showError(this, "Mật khẩu xác nhận không khớp!");
            return;
        }
        JSONObject data = new JSONObject();
        data.put("currentPassword", current);
        data.put("password", next);
        btnSave.setEnabled(false);
        TcpClient.sendRequest("AUTH_CHANGE_PASSWORD", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                TcpClient.setSessionToken("");
                sessionManager.logout();
                UiTheme.showInfo(ChangePasswordDialog.this, "Đã đổi mật khẩu. Vui lòng đăng nhập lại.");
                dispose();
                if (onPasswordChanged != null) onPasswordChanged.run();
            }

            @Override
            public void onError(String message) {
                btnSave.setEnabled(true);
                UiTheme.showError(ChangePasswordDialog.this, message);
            }
        });
    }
}
