package org.mahedi.notification.template;

import java.util.UUID;

public record OrderConfirmedTemplate(String customerName, UUID orderId, Long totalAmount) implements EmailTemplate {

    @Override
    public String getSubject() {
        return "Order Confirmed";
    }

    @Override
    public String getHtml() {

        return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>Order Confirmed</title>
        </head>
        <body style="margin:0; padding:0; background-color:#eef1f5; font-family:Arial, Helvetica, sans-serif; color:#1f2937;">
            <table role="presentation" cellpadding="0" cellspacing="0" border="0" align="center" width="600" style="margin:32px auto; background-color:#ffffff; border-collapse:collapse;">
                <!-- Header -->
                <tr>
                    <td style="background-color:#111827; padding:28px 32px;">
                        <p style="margin:0; color:#ffffff; font-size:18px; font-weight:bold; letter-spacing:1px;">MAHEDI'S STORE</p>
                        <p style="margin:8px 0 0; color:#9ca3af; font-size:12px; letter-spacing:1px;">ORDER CONFIRMATION</p>
                    </td>
                </tr>

                <!-- Body -->
                <tr>
                    <td style="padding:32px 32px 8px 32px;">
                        <h2 style="margin:0 0 12px; font-size:24px; line-height:32px; color:#111827;">Order Confirmed</h2>
                        <p style="margin:0 0 16px; font-size:15px; line-height:24px; color:#4b5563;">Hi {{customerName}},</p>
                        <p style="margin:0 0 24px; font-size:15px; line-height:24px; color:#4b5563;">Thank you for your purchase. We have successfully received your payment and your order is now being processed.</p>

                        <!-- Order Summary -->
                        <table role="presentation" cellpadding="0" cellspacing="0" border="0" width="600" style="width:100%; background-color:#f9fafb; border:1px solid #e5e7eb; border-collapse:collapse;">
                            <tr>
                                <td style="padding:20px 24px;">
                                    <p style="margin:0 0 16px; font-size:12px; font-weight:bold; letter-spacing:1px; color:#6b7280;">ORDER SUMMARY</p>
                                    <table role="presentation" cellpadding="0" cellspacing="0" border="0" width="600" style="width:100%; border-collapse:collapse;">
                                        <tr>
                                            <td style="padding:6px 0; font-size:14px; color:#6b7280;">Order ID</td>
                                            <td style="padding:6px 0; font-size:12px; color:#111827; text-align:right; word-break:break-all; overflow-wrap:anywhere;">{{orderId}}</td>
                                        </tr>
                                        <tr>
                                            <td style="padding:6px 0; font-size:14px; color:#6b7280;">Amount Paid</td>
                                            <td style="padding:6px 0; font-size:14px; color:#111827; text-align:right;">${{amount}}</td>
                                        </tr>
                                        <tr>
                                            <td style="padding:6px 0; font-size:14px; color:#6b7280;">Payment Status</td>
                                            <td style="padding:6px 0; font-size:14px; color:#047857; text-align:right;">Paid</td>
                                        </tr>
                                    </table>
                                </td>
                            </tr>
                        </table>
                    </td>
                </tr>

                <!-- Footer -->
                <tr>
                    <td style="background-color:#f9fafb; padding:20px 32px; text-align:center; border-top:1px solid #e5e7eb;">
                        <p style="margin:0 0 6px; font-size:13px; color:#6b7280;">Need help? Contact us at support@mahedisstore.com</p>
                        <p style="margin:0; font-size:12px; color:#9ca3af;">This is an automated email. Please do not reply directly to this message.</p>
                        <p style="margin:12px 0 0; font-size:12px; color:#9ca3af;">&copy; 2026 Mahedi's Store. All rights reserved.</p>
                    </td>
                </tr>
            </table>
        </body>
        </html>
        """.replace("{{customerName}}", customerName)
                .replace("{{orderId}}", String.valueOf(orderId))
                .replace("{{amount}}", formatAmount(totalAmount));
    }

    private String formatAmount(Long amount) {
        return String.format("%,.2f", amount / 100.0);
    }
}
