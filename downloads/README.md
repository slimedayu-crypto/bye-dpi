# Luma 1.0 Beta 3

[Скачать APK для Android 8 и новее](https://github.com/slimedayu-crypto/bye-dpi/releases/download/v1.0.0-beta3/Luma-1.0-beta3.apk) · [Контрольные суммы](SHA256SUMS) · [Проверки](https://github.com/slimedayu-crypto/bye-dpi/actions/runs/50239539742)

Тестовая сборка из [исходников 100de96](https://github.com/slimedayu-crypto/bye-dpi/tree/100de96a51355970413aad7268a6d42ed1c634b0). Поддерживаются ARM64, ARMv7 и x86‑64. При переходе с предыдущей беты сохраните настройки вручную и удалите старую Luma из-за смены временного ключа подписи.

## SOCKS5

<img src="../docs/proxy.png" width="34%" alt="Главная в режиме SOCKS5">

Укажите в клиенте SOCKS5, адрес `127.0.0.1` и порт `1080`. Оставьте логин и пароль пустыми. Если клиент поддерживает разрешение имён через SOCKS5 и UDP, включите их. Теперь прокси обрабатывает пакеты UDP с именем сайта, и UDP 443 разрешён по умолчанию. В VPN ограничение QUIC настраивается отдельно.

После запуска откройте сайт или видео и вернитесь на главную Luma. В **Диагностике SOCKS5** видны запросы, ответы, ошибки соединения и заблокированные пакеты. Показатели сбрасываются после отключения.

[Изменения Beta 3](https://github.com/slimedayu-crypto/bye-dpi/releases/tag/v1.0.0-beta3) · [Beta 2](https://github.com/slimedayu-crypto/bye-dpi/releases/tag/v1.0.0-beta2) · [Beta 1](https://github.com/slimedayu-crypto/bye-dpi/releases/tag/v1.0.0-beta1)

## Android 13

<p>
  <img src="../docs/android13/device-preview.png" width="30%" alt="Главная до смены темы">
  <img src="../docs/android13/device-themes.png" width="30%" alt="Галерея тем">
  <img src="../docs/android13/device-polar.png" width="30%" alt="Главная после выбора темы Полюс">
</p>

Три снимка выше получены на эмуляторе из установленного APK. Нажатия в настройках, возврат на главную и выбор темы проверены автоматически. В той же сборке проекта прошли 28 модульных и интерфейсных тестов, а также три инструментальных теста на Android 13 в отладочном варианте. Эти проверки не измеряют доступ к конкретному сайту в сети пользователя.
