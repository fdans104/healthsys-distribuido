package com.healthsys.auth.conta;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Envia os e-mails do sistema. No ambiente de desenvolvimento eles caem no Mailpit (http://localhost:8025).
 * Se o servidor de e-mail estiver fora do ar, só registra no log: o cadastro e o pedido de recuperação
 * não falham por isso, e a pessoa pode pedir o reenvio.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String remetente;

    public EmailService(JavaMailSender mailSender, @Value("${healthsys.email.remetente}") String remetente) {
        this.mailSender = mailSender;
        this.remetente = remetente;
    }

    public void enviarConfirmacao(String nome, String para, String link) {
        String texto = "Olá, " + nome + ".\n\n"
                + "Sua conta no HealthSys foi criada. Para ativá-la, confirme o seu e-mail abrindo o link abaixo:\n\n"
                + link + "\n\n"
                + "O link vale por 24 horas. Se você não esperava este e-mail, ignore-o.";
        String html = "<p>Olá, " + escapar(nome) + ".</p>"
                + "<p>Sua conta no <strong>HealthSys</strong> foi criada. Para ativá-la, confirme o seu e-mail:</p>"
                + botao(link, "Confirmar meu e-mail")
                + "<p style=\"color:#666;font-size:13px\">O link vale por 24 horas. "
                + "Se você não esperava este e-mail, ignore-o.</p>";
        enviar(para, "Confirme seu e-mail no HealthSys", texto, html);
    }

    public void enviarRecuperacao(String nome, String para, String link, long validadeMinutos) {
        String texto = "Olá, " + nome + ".\n\n"
                + "Recebemos um pedido para redefinir a sua senha do HealthSys. Para criar uma nova senha, abra o link:\n\n"
                + link + "\n\n"
                + "O link vale por " + validadeMinutos + " minutos e só pode ser usado uma vez. "
                + "Se não foi você que pediu, ignore este e-mail: a sua senha continua a mesma.";
        String html = "<p>Olá, " + escapar(nome) + ".</p>"
                + "<p>Recebemos um pedido para redefinir a sua senha do <strong>HealthSys</strong>.</p>"
                + botao(link, "Criar nova senha")
                + "<p style=\"color:#666;font-size:13px\">O link vale por " + validadeMinutos
                + " minutos e só pode ser usado uma vez. Se não foi você que pediu, ignore este e-mail: "
                + "a sua senha continua a mesma.</p>";
        enviar(para, "Redefinição de senha do HealthSys", texto, html);
    }

    private void enviar(String para, String assunto, String texto, String html) {
        try {
            MimeMessage mensagem = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensagem, true, "UTF-8");
            helper.setFrom(remetente);
            helper.setTo(para);
            helper.setSubject(assunto);
            helper.setText(texto, html);
            mailSender.send(mensagem);
            log.info("E-mail \"{}\" enviado para {}.", assunto, para);
        } catch (MessagingException | MailException e) {
            log.warn("Não foi possível enviar o e-mail \"{}\" para {}: {}", assunto, para, e.getMessage());
        }
    }

    private static String botao(String link, String rotulo) {
        String href = escapar(link);
        return "<p><a href=\"" + href + "\" style=\"display:inline-block;padding:10px 18px;background:#1c7ed6;"
                + "color:#fff;border-radius:6px;text-decoration:none\">" + rotulo + "</a></p>"
                + "<p style=\"font-size:13px\">Ou copie o endereço: " + href + "</p>";
    }

    static String escapar(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
