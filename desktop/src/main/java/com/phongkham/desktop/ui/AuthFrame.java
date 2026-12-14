package com.phongkham.desktop.ui;

import com.phongkham.desktop.config.ClientConfig;
import com.phongkham.desktop.models.User;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.utils.SessionManager;
import org.json.JSONObject;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;

public class AuthFrame extends JFrame {
    private final SessionManager sessionManager = new SessionManager();
    private boolean isLoginMode = true;

    private final JTextField txtServerHost = UiTheme.textField(14);
    private final JTextField txtServerPort = UiTheme.textField(6);
    private final JCheckBox chkTls = new JCheckBox("TLS");

    private final JLabel lblTitle = new JLabel("Phòng Khám Lê Lợi");
    private final JLabel lblSubtitle = new JLabel("Desktop Client (TCP Socket) — Chuyên Khoa Cơ Xương Khớp");

    private final JPanel registerFieldsPanel = new JPanel(new GridBagLayout());
    private final JTextField txtFullName = UiTheme.textField(24);
    private final JTextField txtRegisterPhone = UiTheme.textField(24);
    private final JTextField txtAddress = UiTheme.textField(24);
    private final JTextField txtEmergency = UiTheme.textField(24);

    private final JTextField txtAccount = UiTheme.textField(24);
    private final JPasswordField txtPassword = UiTheme.passwordField(24);

    private final JButton btnSubmit = UiTheme.primaryButton("ĐĂNG NHẬP");
    private final JButton btnToggleMode = UiTheme.secondaryButton("Chưa có tài khoản? Đăng ký ngay");
    private final JButton btnForgot = UiTheme.secondaryButton("Quên mật khẩu?");

    public AuthFrame() {
        super("Phòng Khám Lê Lợi — Đăng nhập Desktop");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setSize(880, 620);
        setMinimumSize(new Dimension(780, 560));
        setLocationRelativeTo(null);

        buildUi();
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(UiTheme.BG_PAGE);

        // Left banner
        JPanel banner = new JPanel();
        banner.setLayout(new BoxLayout(banner, BoxLayout.Y_AXIS));
        banner.setBackground(UiTheme.BG_SIDEBAR);
        banner.setPreferredSize(new Dimension(290, 0));
        banner.setBorder(new EmptyBorder(28, 22, 24, 22));

        JLabel brand = new JLabel("PHÒNG KHÁM LÊ LỢI");
        brand.setForeground(Color.WHITE);
        brand.setFont(new Font("SansSerif", Font.BOLD, 18));

        JLabel desc = new JLabel("<html><body style='width:220px;color:#cbd5e1;'>"
                + "Ứng dụng Desktop kết nối trực tiếp tới máy chủ qua giao thức thuần <b>TCP Socket</b> (JSON UTF-8 &amp; File nhị phân)."
                + "</body></html>");
        desc.setFont(UiTheme.FONT_BODY);

        JLabel serverTitle = new JLabel("Cấu hình kết nối TCP Server");
        serverTitle.setForeground(new Color(212, 212, 216));
        serverTitle.setFont(UiTheme.FONT_BOLD);

        txtServerHost.setText(ClientConfig.getHost());
        txtServerPort.setText(String.valueOf(ClientConfig.getPort()));
        chkTls.setSelected(ClientConfig.isTls());
        chkTls.setForeground(Color.WHITE);
        chkTls.setOpaque(false);

        JPanel hostBox = new JPanel(new GridLayout(3, 1, 4, 6));
        hostBox.setOpaque(false);
        hostBox.setMaximumSize(new Dimension(250, 125));
        hostBox.add(labeledDark("IP / Host:", txtServerHost));
        hostBox.add(labeledDark("Port:", txtServerPort));
        hostBox.add(chkTls);

        JLabel demoTitle = new JLabel("Tài khoản mẫu (MK: 123456)");
        demoTitle.setForeground(new Color(212, 212, 216));
        demoTitle.setFont(UiTheme.FONT_BOLD);

        JPanel quickPanel = new JPanel(new GridLayout(6, 2, 6, 6));
        quickPanel.setOpaque(false);
        quickPanel.setMaximumSize(new Dimension(250, 210));
        addQuickBtn(quickPanel, "Bệnh nhân", "benhnhan@gmail.com");
        addQuickBtn(quickPanel, "Bác sĩ", "bacsi@gmail.com");
        addQuickBtn(quickPanel, "Bác sĩ 2", "bacsi2@phongkham.test");
        addQuickBtn(quickPanel, "Lễ tân", "letan@gmail.com");
        addQuickBtn(quickPanel, "Lễ tân 2", "letan2@gmail.com");
        addQuickBtn(quickPanel, "Phụ tá", "dieuduong@phongkham.test");
        addQuickBtn(quickPanel, "Kế toán", "ketoan@phongkham.test");
        addQuickBtn(quickPanel, "Nhân sự", "nhansu@phongkham.test");
        addQuickBtn(quickPanel, "Vận hành", "vanhanh@phongkham.test");
        addQuickBtn(quickPanel, "Kỹ thuật", "kythuat@phongkham.test");
        addQuickBtn(quickPanel, "Admin", "admin@gmail.com");
        addQuickBtn(quickPanel, "Chủ PK", "chuphongkham@gmail.com");

        banner.add(brand);
        banner.add(Box.createVerticalStrut(10));
        banner.add(desc);
        banner.add(Box.createVerticalStrut(20));
        banner.add(serverTitle);
        banner.add(Box.createVerticalStrut(6));
        banner.add(hostBox);
        banner.add(Box.createVerticalStrut(16));
        banner.add(demoTitle);
        banner.add(Box.createVerticalStrut(8));
        banner.add(quickPanel);
        banner.add(Box.createVerticalGlue());

        // Right auth card
        JPanel rightWrap = new JPanel(new GridBagLayout());
        rightWrap.setBackground(UiTheme.BG_PAGE);
        rightWrap.setBorder(new EmptyBorder(24, 24, 24, 24));

        JPanel card = UiTheme.cardPanel();
        card.setLayout(new BorderLayout(0, 14));
        card.setPreferredSize(new Dimension(470, 480));

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setOpaque(false);
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 22));
        lblTitle.setForeground(UiTheme.TEXT_DARK);
        lblSubtitle.setFont(UiTheme.FONT_BODY);
        lblSubtitle.setForeground(UiTheme.TEXT_MUTED);
        header.add(lblTitle);
        header.add(Box.createVerticalStrut(4));
        header.add(lblSubtitle);
        card.add(header, BorderLayout.NORTH);

        JPanel formWrap = new JPanel();
        formWrap.setLayout(new BoxLayout(formWrap, BoxLayout.Y_AXIS));
        formWrap.setOpaque(false);

        buildRegisterFields();
        registerFieldsPanel.setVisible(false);
        formWrap.add(registerFieldsPanel);

        JPanel commonFields = new JPanel(new GridBagLayout());
        commonFields.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 0, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.25;
        commonFields.add(new JLabel("Email / SĐT:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.75;
        commonFields.add(txtAccount, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.25;
        commonFields.add(new JLabel("Mật khẩu:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.75;
        commonFields.add(txtPassword, gbc);
        formWrap.add(commonFields);

        JScrollPane formScroll = new JScrollPane(formWrap);
        formScroll.setBorder(BorderFactory.createEmptyBorder());
        formScroll.getViewport().setBackground(Color.WHITE);
        card.add(formScroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(0, 8));
        footer.setOpaque(false);
        btnSubmit.setPreferredSize(new Dimension(0, 40));
        footer.add(btnSubmit, BorderLayout.NORTH);

        JPanel subButtons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        subButtons.setOpaque(false);
        subButtons.add(btnToggleMode);
        subButtons.add(btnForgot);
        footer.add(subButtons, BorderLayout.SOUTH);

        card.add(footer, BorderLayout.SOUTH);
        rightWrap.add(card);

        root.add(banner, BorderLayout.WEST);
        root.add(rightWrap, BorderLayout.CENTER);
        setContentPane(root);

        btnSubmit.addActionListener(e -> handleAuthSubmit());
        txtPassword.addActionListener(e -> handleAuthSubmit());
        btnToggleMode.addActionListener(e -> toggleAuthMode());
        btnForgot.addActionListener(e -> showForgotPasswordDialog());
    }

    private JPanel labeledDark(String label, JTextField field) {
        JPanel p = new JPanel(new BorderLayout(6, 0));
        p.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setForeground(new Color(226, 232, 240));
        l.setFont(UiTheme.FONT_SMALL);
        l.setPreferredSize(new Dimension(68, 26));
        p.add(l, BorderLayout.WEST);
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    private void addQuickBtn(JPanel parent, String label, String account) {
        JButton b = UiTheme.flatMonoButton(label, new Color(39, 39, 42), new Color(63, 63, 70),
                Color.WHITE, new Color(82, 82, 91));
        b.setFont(new Font("SansSerif", Font.BOLD, 11));
        b.addActionListener(e -> fillDemoAccount(account));
        parent.add(b);
    }

    private void buildRegisterFields() {
        registerFieldsPanel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 0, 5, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        String[] labels = {"Họ và tên:", "Số điện thoại:", "Địa chỉ:", "SĐT khẩn cấp:"};
        JTextField[] fields = {txtFullName, txtRegisterPhone, txtAddress, txtEmergency};
        for (int i = 0; i < labels.length; i++) {
            gbc.gridx = 0; gbc.gridy = i; gbc.weightx = 0.25;
            registerFieldsPanel.add(new JLabel(labels[i]), gbc);
            gbc.gridx = 1; gbc.weightx = 0.75;
            registerFieldsPanel.add(fields[i], gbc);
        }
    }

    private void fillDemoAccount(String account) {
        if (!isLoginMode) toggleAuthMode();
        txtAccount.setText(account);
        txtPassword.setText("123456");
    }

    private void toggleAuthMode() {
        isLoginMode = !isLoginMode;
        if (isLoginMode) {
            lblTitle.setText("Phòng Khám Lê Lợi");
            lblSubtitle.setText("Desktop Client (TCP Socket) — Chuyên Khoa Cơ Xương Khớp");
            registerFieldsPanel.setVisible(false);
            btnForgot.setVisible(true);
            btnSubmit.setText("ĐĂNG NHẬP");
            btnToggleMode.setText("Chưa có tài khoản? Đăng ký ngay");
        } else {
            lblTitle.setText("Đăng Ký Khám Bệnh");
            lblSubtitle.setText("Tạo hồ sơ bệnh nhân cơ xương khớp để đặt lịch");
            registerFieldsPanel.setVisible(true);
            btnForgot.setVisible(false);
            btnSubmit.setText("ĐĂNG KÝ (OTP)");
            btnToggleMode.setText("Đã có tài khoản? Đăng nhập ngay");
        }
        revalidate();
        repaint();
    }

    private boolean applyServerConfig() {
        String host = txtServerHost.getText().trim();
        String portRaw = txtServerPort.getText().trim();
        if (host.isEmpty()) {
            UiTheme.showError(this, "Vui lòng nhập IP / Host của Server TCP.");
            return false;
        }
        int port;
        try {
            port = Integer.parseInt(portRaw);
            if (port < 1 || port > 65535) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            UiTheme.showError(this, "Port TCP phải là số từ 1 đến 65535.");
            return false;
        }
        ClientConfig.configure(host, port, chkTls.isSelected());
        return true;
    }

    private void handleAuthSubmit() {
        if (!applyServerConfig()) return;
        String account = txtAccount.getText().trim();
        String password = new String(txtPassword.getPassword());
        if (account.isEmpty() || password.isEmpty()) {
            UiTheme.showError(this, "Vui lòng nhập đầy đủ tài khoản và mật khẩu!");
            return;
        }

        if (isLoginMode) {
            JSONObject loginData = new JSONObject();
            loginData.put("account", account);
            loginData.put("password", password);
            btnSubmit.setEnabled(false);
            TcpClient.sendRequest("AUTH_LOGIN", loginData, new TcpClient.ResponseCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    btnSubmit.setEnabled(true);
                    JSONObject userObj = response.optJSONObject("user");
                    if (userObj == null) {
                        UiTheme.showError(AuthFrame.this, "Không thể xác thực tài khoản trên máy chủ.");
                        return;
                    }
                    User user = new User();
                    user.setId(userObj.optInt("id"));
                    user.setFullName(userObj.optString("fullName"));
                    user.setEmail(userObj.optString("email"));
                    user.setPhone(userObj.optString("phone"));
                    user.setRole(userObj.optString("role"));
                    user.setLocked(userObj.optBoolean("isLocked", false));
                    user.setMustChangePassword(userObj.optBoolean("mustChangePassword", false));

                    TcpClient.setSessionToken(response.optString("token"));
                    sessionManager.createLoginSession(user);

                    if (user.isMustChangePassword()) {
                        new ChangePasswordDialog(AuthFrame.this, sessionManager, true, () -> txtPassword.setText("")).setVisible(true);
                    } else {
                        openMainDashboard();
                    }
                }

                @Override
                public void onError(String message) {
                    btnSubmit.setEnabled(true);
                    UiTheme.showError(AuthFrame.this, message);
                }
            });
        } else {
            String fullName = txtFullName.getText().trim();
            String phone = txtRegisterPhone.getText().trim();
            String address = txtAddress.getText().trim();
            String emergency = txtEmergency.getText().trim();

            if (fullName.isEmpty() || phone.isEmpty() || address.isEmpty() || emergency.isEmpty()) {
                UiTheme.showError(this, "Vui lòng nhập đầy đủ Họ tên, SĐT, Địa chỉ và SĐT khẩn cấp!");
                return;
            }
            if (!phone.matches("^(0|\\+84)[35789][0-9]{8}$")) {
                UiTheme.showError(this, "Số điện thoại không hợp lệ (10 số, bắt đầu bằng 03/05/07/08/09).");
                return;
            }
            JSONObject data = new JSONObject();
            data.put("fullName", fullName);
            data.put("phone", phone);
            data.put("email", account.contains("@") ? account : "");
            data.put("address", address);
            data.put("emergencyContactPhone", emergency);
            data.put("password", password);

            requestOtp("AUTH_REGISTER_REQUEST", "AUTH_REGISTER", data, "phone", () -> {
                if (!isLoginMode) toggleAuthMode();
                txtAccount.setText(phone);
                txtPassword.setText("");
                UiTheme.showInfo(AuthFrame.this, "Đã xác minh và tạo tài khoản. Vui lòng đăng nhập.");
            });
        }
    }

    private void showForgotPasswordDialog() {
        if (!applyServerConfig()) return;
        JTextField resetAccount = UiTheme.textField(20);
        JPasswordField newPass = UiTheme.passwordField(20);
        JPanel panel = new JPanel(new GridLayout(2, 2, 8, 8));
        panel.add(new JLabel("Email hoặc SĐT:"));
        panel.add(resetAccount);
        panel.add(new JLabel("Mật khẩu mới (8–128 ký tự):"));
        panel.add(newPass);

        int res = JOptionPane.showConfirmDialog(this, panel, "Đặt lại mật khẩu qua OTP",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        JSONObject data = new JSONObject();
        data.put("account", resetAccount.getText().trim());
        data.put("password", new String(newPass.getPassword()));
        requestOtp("AUTH_RESET_REQUEST", "AUTH_RESET_PASSWORD", data, "account",
                () -> UiTheme.showInfo(AuthFrame.this, "Đã đặt lại mật khẩu. Vui lòng đăng nhập."));
    }

    private void requestOtp(String requestAction, String verifyAction, JSONObject data, String targetField,
                            Runnable onVerified) {
        String target = data.optString(targetField);
        String password = data.optString("password");
        if (target.isEmpty() || password.length() < 8 || password.length() > 128) {
            UiTheme.showError(this, "Nhập tài khoản và mật khẩu từ 8 đến 128 ký tự.");
            return;
        }
        JSONObject req = new JSONObject();
        req.put(targetField, target);
        btnSubmit.setEnabled(false);
        TcpClient.sendRequest(requestAction, req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                btnSubmit.setEnabled(true);
                JSONObject payload = response.optJSONObject("data");
                if (payload == null) {
                    UiTheme.showError(AuthFrame.this, "Máy chủ chưa cấp mã xác minh.");
                    return;
                }
                showOtpDialog(verifyAction, data, payload.optString("challengeId"), onVerified);
            }

            @Override
            public void onError(String message) {
                btnSubmit.setEnabled(true);
                UiTheme.showError(AuthFrame.this, message);
            }
        });
    }

    private void showOtpDialog(String verifyAction, JSONObject data, String challengeId, Runnable onVerified) {
        JTextField otpField = UiTheme.textField(12);
        JPanel p = new JPanel(new BorderLayout(6, 8));
        p.add(new JLabel("<html>Mã xác minh kiểm thử: <b>" + challengeId
                + "</b><br/>Nhập mã OTP 6 chữ số (xem trong server/test-otp/&lt;mã&gt;.txt):</html>"), BorderLayout.NORTH);
        p.add(otpField, BorderLayout.CENTER);
        while (true) {
            int res = JOptionPane.showConfirmDialog(this, p, "Xác minh OTP",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (res != JOptionPane.OK_OPTION) return;
            String candidate = otpField.getText().trim();
            if (!candidate.matches("[0-9]{6}")) {
                UiTheme.showError(this, "Vui lòng nhập đủ 6 chữ số OTP.");
                continue;
            }
            data.put("challengeId", challengeId);
            data.put("otp", candidate);
            TcpClient.sendRequest(verifyAction, data, new TcpClient.ResponseCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    onVerified.run();
                }

                @Override
                public void onError(String message) {
                    UiTheme.showError(AuthFrame.this, message);
                }
            });
            return;
        }
    }

    private void openMainDashboard() {
        MainDashboardFrame dashboard = new MainDashboardFrame(sessionManager);
        dashboard.setVisible(true);
        dispose();
    }
}
