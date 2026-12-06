package pe.odontosync.mail;

import java.net.URI;
import java.time.Duration;
import pe.odontosync.Html;
import pe.odontosync.model.PasswordResetAccount;

/** Plantillas transaccionales. Sin envíos, tokens nuevos, ni dependencias externas. */
public final class EmailPremium {
    public enum AccessPurpose { CLINIC_WELCOME, USER_CREATED, ADMIN_RESET }
    public record Content(String subject, String plain, String html) {}
    private EmailPremium() {}

    public static Content otp(String name, String clinic, String code, Duration validity) {
        String first = safe(name), office = safe(clinic);
        long minutes = Math.max(1, validity.toMinutes());
        String expires = "Válido durante " + minutes + (minutes == 1 ? " minuto." : " minutos.");
        String intro = "Hemos recibido una solicitud de inicio de sesión en tu cuenta de OdontoSync para " + office + ".";
        String warning = "Nunca compartas este código. Si no intentaste iniciar sesión, ignora este mensaje.";
        String panel = """
            <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background:#eff8fa;border:1px solid #c9e2e8;border-radius:12px"><tr><td align="center" style="padding:22px 8px;color:#0b304d">
            <p style="margin:0 0 12px;font-size:11px;font-weight:bold;letter-spacing:1px;color:#17657c">CÓDIGO DE VERIFICACIÓN</p>
            <p style="margin:0 0 12px;font-family:Consolas,'Courier New',monospace;font-size:32px;font-weight:bold;letter-spacing:5px;line-height:1.3">%s</p>
            <p style="margin:0;font-size:13px;color:#17657c">%s</p></td></tr></table>
            """.formatted(esc(code), esc(expires));
        return new Content("Código de seguridad de OdontoSync",
            "Hola " + first + ",\n\n" + intro + "\n\nTu código de seguridad es: " + code + "\n" + expires + "\n\n" + warning + "\n\nEquipo OdontoSync",
            layout("SEGURIDAD DE TU CUENTA", "Verifica tu identidad", first, intro, panel, warning));
    }

    public static Content access(PasswordResetAccount account, String username, String link, AccessPurpose purpose) {
        String first = safe(account.firstName()), clinic = safe(account.clinicName());
        String role = roleLabel(account.role());
        String subject, category, title, intro, action, warning;
        switch (purpose) {
            case CLINIC_WELCOME -> {
                subject = "Bienvenido a OdontoSync | " + clinic;
                category = "BIENVENIDA A ODONTOSYNC";
                title = "Comienza una nueva etapa digital";
                intro = "Tu clínica " + clinic + " ya está registrada en OdontoSync. Configura tu cuenta de administrador para acceder a tu espacio de gestión dental digital.";
                action = "Configurar mi contraseña";
                warning = "Si no esperabas este mensaje, comunícate con el responsable de tu registro. No compartas el enlace.";
            }
            case USER_CREATED -> {
                subject = "OdontoSync | Tu cuenta ha sido creada";
                category = "ACTIVACIÓN DE CUENTA";
                title = "Tu cuenta ha sido creada";
                intro = "El administrador de " + clinic + " ha registrado tu cuenta de OdontoSync. Establece tu contraseña personal para comenzar a utilizar la plataforma.";
                action = "Configurar mi contraseña";
                warning = "El enlace es personal. Si tienes dificultades o no esperabas este correo, comunícate con el administrador de tu clínica.";
            }
            case ADMIN_RESET -> {
                subject = "OdontoSync | El administrador ha restablecido tu acceso";
                category = "SEGURIDAD DE TU CUENTA";
                title = "Restablece tu acceso";
                intro = "El administrador de " + clinic + " ha restablecido tus credenciales de OdontoSync. Establece una nueva contraseña personal para volver a ingresar.";
                action = "Establecer nueva contraseña";
                warning = "Si no esperabas este cambio, comunícate con el administrador de tu clínica. No compartas el enlace.";
            }
            default -> throw new IllegalArgumentException("Tipo de correo no válido.");
        }
        String validity = "El enlace es de un solo uso y vence en 24 horas. Después, inicia sesión y verifica el código OTP.";
        String details = details(clinic, username, role);
        String plain = "Hola " + first + ",\n\n" + intro + "\n\nClínica: " + clinic + "\nNombre de usuario: " + safe(username)
            + (role.isEmpty() ? "" : "\nPerfil: " + role) + "\n\n" + action + ": " + link + "\n\n" + validity + "\n" + warning + "\n\nEquipo OdontoSync";
        return new Content(subject, plain, layout(category, title, first, intro, details + button(link, action, validity), warning));
    }

    public static Content recovery(PasswordResetAccount account, String link) {
        String first = safe(account.firstName()), clinic = safe(account.clinicName());
        String intro = "Hemos recibido una solicitud para restablecer la contraseña de tu cuenta de OdontoSync en " + clinic + ".";
        String validity = "El enlace es de un solo uso y vence en 15 minutos.";
        String warning = "Si no solicitaste este cambio, ignora este correo. No compartas el enlace.";
        return new Content("Restablece tu contraseña de OdontoSync",
            "Hola " + first + ",\n\n" + intro + "\n\nRestablecer contraseña: " + link + "\n\n" + validity + "\n" + warning + "\n\nEquipo OdontoSync",
            layout("PROTECCIÓN DE TU CUENTA", "Recupera tu acceso", first, intro, button(link, "Restablecer contraseña", validity), warning));
    }

    private static String details(String clinic, String username, String role) {
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#f0f7fa;border:1px solid #d4e5eb;border-radius:10px\"><tr><td style=\"padding:18px 20px\">"
            + "<p style=\"font-size:11px;letter-spacing:1px;font-weight:bold;margin:0 0 14px;color:#17657c\">INFORMACIÓN DE TU CUENTA</p>"
            + field("Clínica", clinic) + field("Nombre de usuario", safe(username))
            + (role.isEmpty() ? "" : field("Perfil asignado", role)) + "</td></tr></table>";
    }
    private static String field(String label, String value) {
        return "<p style=\"margin:8px 0 3px;font-size:12px;color:#526975\">" + esc(label) + "</p><p style=\"margin:0 0 10px;color:#0b304d;font-size:16px;font-weight:bold;overflow-wrap:anywhere;word-break:break-word\">" + esc(value) + "</p>";
    }
    private static String button(String link, String action, String validity) {
        // Los enlaces provienen del servicio existente, no de datos ingresados por el destinatario.
        String url = esc(link);
        return """
            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"><tr><td height="20"></td></tr>
            <tr><td align="center" bgcolor="#0d7490" style="border-radius:8px;mso-padding-alt:15px 18px"><a href="%s" style="display:block;padding:15px 18px;color:#ffffff;font-size:15px;font-weight:bold;text-decoration:none;border-radius:8px">%s</a></td></tr></table>
            <p style="font-size:13px;line-height:1.6;color:#17657c;margin:14px 0 8px">%s</p>
            <p style="font-size:12px;color:#526975;line-height:1.5;margin:10px 0 0">Si el botón no funciona, copia este enlace en tu navegador:<br><span style="word-break:break-all;overflow-wrap:anywhere;color:#17657c">%s</span></p>
            """.formatted(url, esc(action), esc(validity), url);
    }
    private static String layout(String category, String title, String first, String intro, String main, String warning) {
        String logo = logoUrl(System.getenv("ODONTOSYNC_PUBLIC_URL"));
        // El texto de marca permanece visible aun si el cliente bloquea imágenes.
        String mark = logo.isEmpty() ? "" : "<img src=\"" + esc(logo) + "\" width=\"224\" height=\"56\" alt=\"OdontoSync\" style=\"display:block;margin:0 auto 8px;border:0;max-width:100%;height:auto;color:#ffffff\">";
        String wordmark = logo.isEmpty() ? "<span style=\"font-size:25px;font-weight:bold;color:#ffffff\">ODONTO<span style=\"color:#64dbd1\">SYNC</span></span><br><span style=\"font-size:11px;letter-spacing:1px;color:#d5e8ef\">GESTIÓN DENTAL DIGITAL</span>" : "";
        return """
            <!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>OdontoSync</title></head>
            <body style="margin:0;padding:0;background:#edf4f7;font-family:Arial,Helvetica,sans-serif;color:#294252;-webkit-text-size-adjust:100%%">
            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" bgcolor="#edf4f7"><tr><td align="center" style="padding:24px 10px">
            <!--[if mso]><table role="presentation" width="600" cellpadding="0" cellspacing="0"><tr><td><![endif]-->
            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:600px;background:#ffffff;border:1px solid #dce8ed;border-radius:14px">
            <tr><td align="center" bgcolor="#0b304d" style="padding:24px 18px;border-radius:13px 13px 0 0">%s%s</td></tr>
            <tr><td height="4" bgcolor="#20b9b4" style="font-size:0;line-height:0">&nbsp;</td></tr>
            <tr><td style="padding:30px 24px 24px;font-size:15px;line-height:1.65">
            <p style="margin:0 0 8px;font-size:11px;font-weight:bold;letter-spacing:1.2px;color:#17657c">%s</p>
            <h1 style="margin:0 0 24px;font-size:27px;line-height:1.2;color:#0b304d">%s</h1>
            <p style="margin:0 0 10px;font-weight:bold;color:#0b304d">Hola, %s.</p>
            <p style="margin:0 0 22px;color:#435d6c;overflow-wrap:anywhere;word-break:break-word">%s</p>
            %s
            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="margin-top:24px;background:#f3f7f9;border-left:3px solid #20b9b4;border-radius:5px"><tr><td style="padding:14px 16px;font-size:13px;line-height:1.5;color:#435d6c"><strong style="color:#0b304d">Información importante</strong><br>%s</td></tr></table>
            <p style="margin:24px 0 0;font-size:14px;color:#435d6c">Saludos,<br><strong style="color:#0b304d">Equipo OdontoSync</strong></p></td></tr>
            <tr><td align="center" bgcolor="#0b304d" style="padding:22px 18px;border-radius:0 0 13px 13px;font-size:12px;line-height:1.7;color:#d5e8ef">
            <strong style="color:#ffffff;font-size:14px;letter-spacing:1px">ODONTOSYNC</strong><br>Tecnología para una mejor gestión odontológica.<br>
            <a href="https://odontosync-web.pages.dev/" style="color:#81e1da;text-decoration:underline">odontosync-web.pages.dev</a><br>Este correo ha sido generado automáticamente.</td></tr></table>
            <!--[if mso]></td></tr></table><![endif]--></td></tr></table></body></html>
            """.formatted(mark, wordmark, esc(category), esc(title), esc(first), esc(intro), main, esc(warning));
    }
    static String logoUrl(String raw) {
        if (raw == null || raw.isBlank()) return "";
        try {
            URI base = URI.create(raw.trim());
            if (!"https".equalsIgnoreCase(base.getScheme()) || base.getHost() == null || base.getRawUserInfo() != null
                || base.getRawQuery() != null || base.getRawFragment() != null) return "";
            return base.toASCIIString().replaceAll("/+$", "") + "/brand/logo-email.png";
        } catch (IllegalArgumentException ex) { return ""; }
    }
    private static String roleLabel(String raw) {
        if (raw == null) return "";
        return switch (raw) {
            case "ADMINISTRADOR" -> "Administrador";
            case "ODONTOLOGO" -> "Odontólogo";
            case "RECEPCIONISTA" -> "Recepcionista";
            default -> "";
        };
    }
    private static String safe(String raw) {
        return raw == null || raw.isBlank() ? "usuario" : raw.replaceAll("[\\r\\n\\t]", " ").trim();
    }
    private static String esc(String raw) { return Html.escape(raw); }
}
