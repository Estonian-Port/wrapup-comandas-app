# WrapUp Comandas App (Sunmi V2 Pro)

Aplicación Android liviana para convertir una terminal **Sunmi V2 Pro** en un servidor de impresión térmica en red local (puerto `9100`), reemplazando RawBT y eliminando marcas de agua.

## Características

- **Servidor TCP en puerto `9100`:** Recibe comandos ESC/POS crudos (`sendRAWData`) directamente desde la aplicación de escritorio.
- **Servicio en primer plano (`Foreground Service`):** Mantiene el servidor activo con notificación persistente y `PARTIAL_WAKE_LOCK` para seguir recibiendo comandas aunque la pantalla se apague.
- **Interfaz simple:**
  - Tarjeta de estado en tiempo real (`Impresora conectada` / `Desconectada` / `Servidor detenido`).
  - Botón único centrado para **Iniciar / Detener** el servicio.
  - Visualización de la dirección IP local y puerto expuesto.

## Estructura principal

- `app/src/main/java/com/estonianport/wrapup_comandas_app/PrintServerService.kt`: Servicio en segundo plano, conexión con `InnerPrinterManager` de Sunmi, `WakeLock` y socket TCP `:9100`.
- `app/src/main/java/com/estonianport/wrapup_comandas_app/MainActivity.kt`: Pantalla de control y monitoreo del estado.
- `app/src/main/res/drawable/ic_printer.png`: Ícono de la aplicación y de la notificación.

## Requisitos

- Terminal **Sunmi V2 Pro** (o dispositivo Sunmi compatible con `InnerPrinterManager`).
- Java / JDK y Android SDK configurados en el entorno local (`local.properties`).
- Red Wi-Fi local compartida entre la PC de escritorio y la terminal Sunmi.

## Compilación

Desde la raíz del proyecto:

```bash
./gradlew assembleDebug


## Instalación rápida por internet (Wi-Fi local)

1. Averiguá la IP local de tu computadora:

   hostname -I

   (Anotá la primera IP que aparece, por ejemplo 192.168.100.10)

2. Levantá un servidor HTTP temporal en la carpeta del APK:

   cd app/build/outputs/apk/debug
   python3 -m http.server 8000

3. Desde el navegador de la Sunmi V2 Pro, entrá a:

   http://<IP_DE_TU_PC>:8000/app-debug.apk

4. Tocá el archivo descargado para instalar o actualizar la app.

5. Cuando termines, cerrá el servidor en la PC presionando Ctrl + C.
