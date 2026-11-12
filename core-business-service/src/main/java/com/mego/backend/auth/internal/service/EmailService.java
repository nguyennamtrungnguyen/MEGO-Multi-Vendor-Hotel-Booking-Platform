package com.mego.backend.auth.internal.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Service gửi email hệ thống MeGo.
 * Mọi email được gửi bất đồng bộ ({@code @Async}) để không block luồng chính.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    /**
     * Gửi email chứa mã OTP xác minh tài khoản.
     *
     * @param toEmail   địa chỉ email người nhận
     * @param otpCode   mã OTP 6 chữ số
     * @param fullName  tên người nhận (để cá nhân hóa nội dung)
     */
    @Async
    public void sendOtpEmail(String toEmail, String otpCode, String fullName) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(toEmail);
            helper.setSubject("MeGo – Mã xác minh tài khoản của bạn");
            helper.setText(buildOtpEmailHtml(fullName, otpCode), true); // true = HTML

            mailSender.send(message);
            log.info("[EmailService] Đã gửi OTP tới: {}", toEmail);

        } catch (MessagingException e) {
            log.error("[EmailService] Gửi OTP thất bại tới {}: {}", toEmail, e.getMessage());
            // Không throw để tránh rollback transaction – lỗi email log riêng
        }
    }

    /**
     * Gửi email khôi phục mật khẩu.
     */
    @Async
    public void sendPasswordResetEmail(String toEmail, String resetLink, String fullName) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(toEmail);
            helper.setSubject("MeGo – Yêu cầu đặt lại mật khẩu");
            helper.setText(buildResetPasswordEmailHtml(fullName, resetLink), true);

            mailSender.send(message);
            log.info("[EmailService] Đã gửi email đặt lại mật khẩu tới: {}", toEmail);

        } catch (MessagingException e) {
            log.error("[EmailService] Gửi email đặt lại mật khẩu thất bại tới {}: {}", toEmail, e.getMessage());
        }
    }

    /**
     * Gửi lời mời làm nhân viên đối tác kèm link đặt mật khẩu.
     */
    @Async
    public void sendStaffInviteEmail(String toEmail, String inviteLink, String fullName, String partnerName, int validHours) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(toEmail);
            helper.setSubject("MeGo – Lời mời làm nhân viên " + (partnerName != null ? partnerName : "đối tác"));
            helper.setText(buildStaffInviteEmailHtml(fullName, partnerName, inviteLink, validHours), true);

            mailSender.send(message);
            log.info("[EmailService] Đã gửi lời mời nhân viên tới: {}", toEmail);
        } catch (MessagingException e) {
            log.error("[EmailService] Gửi lời mời nhân viên thất bại tới {}: {}", toEmail, e.getMessage());
        }
    }

    private String buildStaffInviteEmailHtml(String fullName, String partnerName, String inviteLink, int validHours) {
        return """
                <div style="font-family: Arial, sans-serif; max-width: 480px; margin: auto;
                            border: 1px solid #e0e0e0; border-radius: 8px; padding: 32px;">
                  <h2 style="color: #FF6B35; margin-bottom: 4px;">MeGo Partner</h2>
                  <p style="color: #555;">Xin chào <strong>%s</strong>,</p>
                  <p style="color: #555;"><strong>%s</strong> đã mời bạn làm nhân viên trên cổng đối tác MeGo.
                     Hãy đặt mật khẩu để kích hoạt tài khoản và đăng nhập tại trang đối tác.</p>
                  <div style="text-align: center; margin: 24px 0;">
                    <a href="%s" style="background-color: #1677FF; color: white; padding: 12px 24px;
                               text-decoration: none; border-radius: 6px; font-weight: bold; display: inline-block;">
                      Đặt mật khẩu &amp; kích hoạt
                    </a>
                  </div>
                  <p style="color: #888; font-size: 13px;">⏱ Liên kết có hiệu lực trong <strong>%d giờ</strong>.
                     Nếu bạn không biết về lời mời này, vui lòng bỏ qua email.</p>
                  <hr style="border: none; border-top: 1px solid #eee; margin: 24px 0;">
                  <p style="color: #bbb; font-size: 11px; text-align: center;">© 2026 MeGo – Đặt phòng khách sạn trực tuyến</p>
                </div>
                """.formatted(fullName != null ? fullName : "bạn", partnerName != null ? partnerName : "Đối tác", inviteLink, validHours);
    }

    private String buildResetPasswordEmailHtml(String fullName, String resetLink) {
        return """
                <div style="font-family: Arial, sans-serif; max-width: 480px; margin: auto;
                            border: 1px solid #e0e0e0; border-radius: 8px; padding: 32px;">
                  <h2 style="color: #FF6B35; margin-bottom: 4px;">MeGo</h2>
                  <p style="color: #555;">Xin chào <strong>%s</strong>,</p>
                  <p style="color: #555;">Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản MeGo của bạn.</p>
                  <div style="text-align: center; margin: 24px 0;">
                    <a href="%s" style="background-color: #1677FF; color: white; padding: 12px 24px;
                               text-decoration: none; border-radius: 6px; font-weight: bold; display: inline-block;">
                      Đặt lại mật khẩu
                    </a>
                  </div>
                  <p style="color: #888; font-size: 13px;">
                    ⏱ Liên kết có hiệu lực trong <strong>30 phút</strong>.<br>
                    Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email và mật khẩu của bạn vẫn an toàn.
                  </p>
                  <hr style="border: none; border-top: 1px solid #eee; margin: 24px 0;">
                  <p style="color: #bbb; font-size: 11px; text-align: center;">
                    © 2026 MeGo – Đặt phòng khách sạn trực tuyến
                  </p>
                </div>
                """.formatted(fullName, resetLink);
    }

    /**
     * Tạo nội dung HTML cho email OTP.
     */
    private String buildOtpEmailHtml(String fullName, String otpCode) {
        return """
                <div style="font-family: Arial, sans-serif; max-width: 480px; margin: auto;
                            border: 1px solid #e0e0e0; border-radius: 8px; padding: 32px;">
                  <h2 style="color: #FF6B35; margin-bottom: 4px;">MeGo</h2>
                  <p style="color: #555;">Xin chào <strong>%s</strong>,</p>
                  <p style="color: #555;">Mã xác minh tài khoản MeGo của bạn là:</p>
                  <div style="text-align: center; margin: 24px 0;">
                    <span style="font-size: 40px; font-weight: bold; letter-spacing: 8px;
                                 color: #FF6B35; background: #FFF3EF; padding: 12px 24px;
                                 border-radius: 8px;">%s</span>
                  </div>
                  <p style="color: #888; font-size: 13px;">
                    ⏱ Mã có hiệu lực trong <strong>10 phút</strong>.<br>
                    Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này.
                  </p>
                  <hr style="border: none; border-top: 1px solid #eee; margin: 24px 0;">
                  <p style="color: #bbb; font-size: 11px; text-align: center;">
                    © 2026 MeGo – Đặt phòng khách sạn trực tuyến
                  </p>
                </div>
                """.formatted(fullName, otpCode);
    }
}
