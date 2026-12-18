package dev.luma;

import java.util.concurrent.atomic.AtomicLong;

/** Session counters only. Never persist client data or destination names. */
final class ProxyStats {
    final AtomicLong greetings=new AtomicLong(), tcp=new AtomicLong(), replies=new AtomicLong();
    final AtomicLong udp=new AtomicLong(), udpReplies=new AtomicLong(), quicBlocked=new AtomicLong();
    final AtomicLong ipv6Blocked=new AtomicLong(), dnsErrors=new AtomicLong(), connectErrors=new AtomicLong();
    final AtomicLong protocolErrors=new AtomicLong(), dropped=new AtomicLong();

    String status() {
        if (replies.get()+udpReplies.get()>0) return "Есть ответы";
        if (tcp.get()+udp.get()>0) return "Ждём ответ";
        if (greetings.get()>0) return "Клиент подключался";
        return "Ждём клиент";
    }
    String details() {
        String numbers="Подключения SOCKS5  ·  "+greetings.get()+
            "\nTCP с ответом  ·  "+replies.get()+" из "+tcp.get()+
            "\nUDP  ·  отправлено "+udp.get()+", получено "+udpReplies.get()+
            "\nОшибки DNS  ·  "+dnsErrors.get()+"    TCP  ·  "+connectErrors.get()+
            "\nОтброшено UDP  ·  "+dropped.get();
        StringBuilder hints=new StringBuilder();
        if (protocolErrors.get()>0) hints.append("\nНеверное подключение  ·  ").append(protocolErrors.get())
            .append(". Выбери SOCKS5 без логина и пароля.");
        if (ipv6Blocked.get()>0) hints.append("\nIPv6 отключён  ·  ").append(ipv6Blocked.get())
            .append(". Передавай домен через SOCKS5 или выбери IPv4 в клиенте.");
        if (quicBlocked.get()>0) hints.append("\nUDP 443 заблокирован  ·  ").append(quicBlocked.get())
            .append(". Для видео попробуй снять ограничение QUIC в настройках SOCKS5.");
        if (dnsErrors.get()>0) hints.append("\nНе удалось получить адрес. Проверь настройки DNS.");
        if (greetings.get()==0) hints.append("\nКлиент пока не обращался по SOCKS5. Сам запуск прокси не меняет маршрут приложений.");
        else if (replies.get()+udpReplies.get()==0) hints.append("\nПока нет ответов. Если клиент запускает свой VPN, исключи в нём Luma во избежание петли.");
        return hints.length()==0?numbers:numbers+"\n"+hints;
    }
}
