# Novedades de FamiChat

## 2.9.54
- **Privacidad y borrador de Momentos más confiables**: Ahora `¿Quién puede ver mis momentos?` y `¿Quién puede llamarme?` respetan exactamente una selección vacía al volver a abrir el diálogo, y el editor de momentos de texto ya no borra lo que escribiste si tu audiencia por defecto termina de cargar después.
- **Confirmación antes de borrar y aviso real al marcar vistos**: Al eliminar un momento desde `Mis momentos publicados` ahora aparece una confirmación previa para evitar borrados accidentales, y `Marcar todos como vistos` te avisa con precisión si algún momento no se pudo actualizar por conexión.
- **Recordatorios limpios y mejor accesibilidad**: Los recordatorios de llamadas programadas vencidos se identifican claramente y se eliminan solos tras mostrarse la notificación; además, se amplió el área táctil a 48 dp en los controles de diálogos y en el botón para añadir otro momento, se ajustó la cuadrícula de emojis al crear grupos y se actualizó el mensaje vacío de la pestaña `Grupos`.

## 2.9.53
- **Menú de 3 puntos en Momentos**: Ahora la pestaña `Momentos` incluye su propio menú superior con opciones útiles adaptadas a tus estados familiares.
- **Privacidad, gestión y silencio de momentos**: Puedes definir quién ve por defecto tus nuevos momentos (`Toda la familia` o `Familiares elegidos`), revisar vistas y eliminar rápidamente en `Mis momentos publicados`, silenciar familiares en `Momentos silenciados`, marcar todos como vistos al instante o abrir `Ajustes`.

## 2.9.52
- **Cierre automático y diseño estable en el menú por pestaña**: Al cambiar entre `Chats`, `Grupos`, `Llamadas` y `Momentos`, cualquier menú abierto se cierra automáticamente para mostrar de inmediato las opciones correctas de la pestaña actual.
- **Ventana fluida de Llamadas programadas**: Se corrigió el diálogo para agendar recordatorios de llamada eliminando bloqueos de diseño al abrir el formulario de programación.

## 2.9.51
- **Menú de 3 puntos personalizado por pestaña**: Ahora el menú superior cambia según la sección que estás viendo en lugar de mostrar siempre las opciones del perfil principal.
- **Nuevas opciones en Llamadas**: Incluye `¿Quién puede llamarme?` (todos, solo administradores o familiares elegidos), `Borrar registro de llamadas`, `Llamadas programadas` con recordatorios por fecha y hora, y acceso directo a `Ajustes`.
- **Opciones prácticas en Grupos**: Desde la pestaña `Grupos` ahora puedes silenciar grupos rápidamente o crear un grupo familiar nuevo (para administradores), además de ir a `Mi perfil` o `Ajustes`.

## 2.9.50
- **Llamadas y videollamadas corregidas entre todos los familiares**: Se eliminaron bloqueos de permisos y pérdidas de señalización WebRTC (ICE y SDP) para que cualquier familiar pueda llamar al administrador o entre ellos con audio y video en tiempo real, incluyendo la devolución de llamada correcta desde la pestaña `Llamadas`.
- **Sin pantalla negra ni reconexión atorada**: El fondo con el avatar del contacto se mantiene visible hasta enlazar una imagen real y la conexión se recupera automáticamente si la señal de red tarda en responder.
- **Botón Colgar siempre legible**: Los controles de videollamada se organizan en dos filas equilibradas en pantallas compactas para evitar saltos de línea o cortes en `Colgar`.

## 2.9.49
- **Llamadas y videollamadas entre familiares habilitadas de inmediato**: Se optimizó el flujo de recepción de llamadas (`rawCalls`) para que los miembros de la familia reciban notificaciones y alertas de llamada en tiempo real sin requerir retrasos de inicio, permitiendo que cualquier familiar marque a otros o al administrador sin restricciones de canal.

## 2.9.48
- **Llamadas y videollamadas entre todos los familiares**: Se corrigieron bloqueos de señalización y resolución de destinatarios para que cualquier integrante pueda llamar a otro o al administrador en voz y video, priorizando puertos compatibles con redes móviles (80 UDP/TCP y 443 TCP/TLS) en OpenRelay y sincronizando automáticamente en la nube el servidor TURN de la familia.
- **Sin cuadro negro al conectar videollamadas**: Ahora el avatar y el nombre del familiar permanecen visibles mientras termina de enlazar el video real, evitando pantallas negras intermedias.
- **Controles de videollamada alineados**: Se ajustó la barra inferior para que los botones `Girar` y `Colgar` nunca se encimen ni corten texto en pantallas compactas.

## 2.9.47
- **Animación al subir por conversaciones antiguas**: Ahora cada emoji enviado anteriormente vuelve a reproducir su animación una sola vez cada vez que entra de nuevo en pantalla al desplazarte por el historial del chat, quedando en reposo mientras sigues viéndolo fijo.
- **Desplazamiento suave**: Los emojis antiguos aparecen en su tamaño completo sin encogerse al entrar por el borde superior y se mantienen guardados en caché para reproducirse al instante sin usar datos de nuevo.

## 2.9.46
- **Sin círculos ni frames congelados al terminar la animación**: Se corrigió un problema donde la recarga del archivo animado cancelaba a mitad de vuelo el efecto de partículas, dejando círculos de colores congelados alrededor del emoji y la animación deformada.
- **Efectos limpios y fieles a Telegram**: Ahora la decodificación termina antes de disparar la reproducción y las explosiones de partículas siempre se limpian al terminar o interrumpirse, mostrando únicamente destellos temáticos (corazones, confeti, chispas y llamas) sin puntos genéricos sobre emojis de caras o gestos.

## 2.9.45
- **Movimiento inmediato al enviar y recibir emojis**: Se corrigió la reproducción automática inicial para que las animaciones de Telegram comiencen a moverse al instante al enviarse o recibirse (sin esperar a tocar el emoji ni perder el arranque durante el acomodo en pantalla).
- **Carga real del catálogo completo de Telegram y precarga inteligente**: Se corrigió la lectura del catálogo oficial de más de 1,100 emojis animados de Telegram (WebP y Lottie) con enlaces directos sin archivos vacíos ni tiempos de espera cortos, y se agregó precarga automática desde que tocas un emoji en el selector para que al enviarlo ya esté listo al momento.

## 2.9.44
- **Gestos y movimientos exactos estilo Telegram en el chat**: En Android 9 y superior ahora se priorizan las animaciones oficiales pre-renderizadas desde el motor de Telegram (WebP animado), conservando al 100% sus expresiones faciales, gestos, capas y suavidad sin que el motor estándar de Lottie recorte efectos ni caiga antes en otro estilo.
- **Tamaño grande, efectos expansivos y repetición precisa al tocar**: Los emojis enviados solos ahora se muestran más grandes y expresivos (como en Telegram), sus efectos interactivos de corazones, chispas, llamas y confeti se expanden fuera del contorno sin recortarse, y cada toque reinicia la animación desde el primer fotograma con respuesta háptica.

## 2.9.43
- **Selector completo de emojis estilo Telegram**: Se amplió el panel de emojis del chat con cientos de emojis organizados por categorías (`Recientes`, `Caras y personas`, `Animales y naturaleza`, `Comida y bebida`, `Actividades`, `Viajes y lugares`, `Objetos`, `Símbolos` y `Banderas`).
- **Buscador, recientes y botón de borrar integrados**: Ahora puedes buscar cualquier emoji por nombre en español o inglés desde la barra `Buscar`, saltar entre categorías con los íconos superiores, mantener tus emojis recientes guardados y borrar emojis o texto con el botón de retroceso dentro del panel.

## 2.9.42
- **Emojis siempre visibles y con movimiento inmediato al enviarse**: Se corrigió el problema donde algunas animaciones Lottie incompatibles o superposiciones transparentes ocultaban el emoji dejando el espacio vacío hasta tocarlo. Ahora cada animación vectorial valida que tenga contenido visible en reposo y durante todo el movimiento; si no, cambia automáticamente al formato animado WebP o al emoji expresivo visible.
- **Limpieza automática de caché anterior**: Se renovó el almacenamiento temporal de emojis para descartar animaciones vacías guardadas en versiones previas y reproducir el movimiento de entrada al instante justo al mandar el mensaje.

## 2.9.41
- **Movimientos vectoriales garantizados en más de 600 emojis**: Además de las animaciones estilo Telegram (TGS / Lottie y WebP), se integró el catálogo vectorial oficial de emojis animados Lottie como respaldo automático y se corrigió el arranque de la reproducción para que la animación nunca se pierda mientras descarga o al adjuntar la vista.
- **Gestos expresivos únicos en todo momento**: Cada emoji sin texto ejecuta su movimiento una sola vez al enviarlo, recibirlo o tocarlo (incluyendo gestos expresivos de respaldo si estás sin conexión) y alterna variantes de efecto al volver a tocarlo.

## 2.9.40
- **Reproducción única estilo Telegram en emojis sin texto**: Los mensajes de 1 a 3 emojis sin texto se muestran grandes sin burbuja y reproducen su animación vectorial (TGS / Lottie o WebP animado) una sola vez al enviarlos, recibirlos o tocarlos, quedando en reposo al terminar sin repetirse infinitamente.
- **Múltiples variantes de animación al tocar**: En emojis que cuentan con más de una animación o efecto interactivo en el catálogo, cada toque alterna entre las distintas variantes disponibles con respuesta elástica y partículas.

## 2.9.39
- **Sincronización y acceso sin errores de permisos en perfiles históricos**: Se actualizaron las reglas de seguridad y las validaciones de la app para que perfiles antiguos (incluyendo fotos o campos heredados de versiones previas) puedan reclamar dispositivo, actualizar presencia y registrar notificaciones sin provocar errores `PERMISSION_DENIED`.
- **Verificación estricta antes de escribir en la nube**: La app ahora confirma primero la pertenencia activa a la familia y la propiedad del perfil antes de enviar actualizaciones de presencia, vinculación de dispositivo o tokens push al iniciar o cambiar de estado.

## 2.9.38
- **Carga de emojis y efectos más confiable tras cortes de red**: Si una conversación se abre sin conexión, la lista de emojis animados y efectos vuelve a cargarse automáticamente en cuanto regresa el internet, además de ampliar la búsqueda directa para reacciones y banderas en TGS / Lottie.
- **Limpieza automática de respaldos dañados y ajuste inicial al final del chat**: Se evita que un respaldo WebP incompleto bloquee la animación y se asegura el desplazamiento completo hasta el último mensaje incluso en mensajes altos con encabezado de fecha.

## 2.9.37
- **Emojis vectoriales TGS / Lottie como formato principal**: Ahora en todas las versiones de Android los emojis animados cargan primero el formato vectorial puro TGS / Lottie (estilo nativo de Telegram), conservando el respaldo automático a WebP animado si algún emoji específico requiere compatibilidad adicional.

## 2.9.36
- **Mensajes y emojis siempre visibles sobre el cuadro de escritura**: Al abrir el selector de emojis, escribir varias líneas o enviar un emoji desde el panel, la conversación se ajusta automáticamente hacia arriba para que el último mensaje y el emoji enviado nunca queden ocultos detrás de la barra de entrada.
- **Panel de emojis más cómodo y adaptable**: El selector de emojis ahora cuenta con desplazamiento vertical suave y áreas táctiles más amplias para elegir cualquier emoji sin cubrir la conversación.

## 2.9.35
- **Protección reforzada en inicio y respaldo de perfiles**: Se evitaron escrituras innecesarias de sincronización y presencia cuando un perfil pertenece a otro dispositivo o aún no ha sido autorizado como administrador, eliminando errores de permisos en Firestore al abrir la app o cambiar de perfil.
- **Compatibilidad total con perfiles históricos**: Las reglas de seguridad permiten ahora actualizar presencia en perfiles antiguos que conservaban tokens acumulados o marcas de tiempo numéricas, manteniendo estrictos los límites de seguridad.

## 2.9.34
- **Cambio de perfil y sincronización en la nube más confiables**: Se corrigieron errores de permisos al reclamar perfiles familiares o cerrar sesión hacia el selector de perfiles, evitando reintentos repetidos y validando la pertenencia a la familia antes de sincronizar la presencia.
- **Compatibilidad mejorada con perfiles antiguos y tokens de notificación**: Se actualizó la protección en la nube para admitir perfiles antiguos sin pérdida de seguridad, manteniendo el bloqueo frente a usos no autorizados y limitando correctamente los tokens de notificación.

## 2.9.33
- **Carga instantánea en formato WebP animado estilo Telegram**: En Android 9 y superior ahora se descargan primero las animaciones WebP pre-renderizadas originales estilo Telegram sin esperar catálogos ni manifiestos previos, logrando reproducción continua y fiel en pantalla.
- **Reproducción garantizada al mostrar el mensaje y movimiento expresivo continuo**: Se corrigió el arranque de animaciones al adjuntar la vista en el historial del chat, los efectos interactivos cargan en segundo plano sin bloquear y los emojis de respaldo muestran movimiento orgánico continuo (latido, rebote, brillo o balanceo) respetando la preferencia de reducir animaciones.

## 2.9.32
- **Corrección de rutas y movimiento continuo estilo Telegram**: Se corrigieron las rutas de descarga de animaciones Lottie y TGS (`/lottie/animated/` y `/tgs/animated/`) para cargar correctamente los emojis animados originales estilo Telegram en lugar de los emojis estáticos del sistema.
- **Animación continua en pantalla y respaldo automático**: Los emojis grandes en el chat ahora reproducen su movimiento fluido de forma continua como en Telegram, incorporan respaldo automático a WebP animado si algún archivo vectorial falla y mantienen el efecto de rebote y partículas al tocarlos.

## 2.9.31
- **Emojis animados estilo Telegram en el chat**: Se reemplazó por completo el estilo anterior por animaciones vectoriales fluidas estilo Telegram (Lottie / TGS), con gestos expresivos, elasticidad con rebote orgánico al llegar y al tocarlos, y caché local automático sin afectar tu base de datos.
- **Efectos interactivos de partículas al tocar**: Al tocar emojis especiales sin texto (como ❤️, 😘, 🎉, 🔥, ✨, 😂 o 👏) se disparan destellos, corazones flotantes, chispas o confeti alrededor del mensaje con vibración suave.
- **Selector de emojis ampliado**: Se añadieron nuevos emojis expresivos en el panel del chat para usarlos directamente.

## 2.9.30
- **Corrección urgente del cierre inmediato al abrir**: Se desactivó la reducción agresiva de código y recursos en la compilación de lanzamiento (que había vuelto a activarse en la 2.9.28 y provocaba el parpadeo y cierre instantáneo al iniciar), restaurando la apertura normal y estable de la aplicación.
- **Transición de tema y pantalla inicial más compatible**: Se estandarizó el tema base de la ventana principal y se protegió el cierre de la pantalla de bienvenida para evitar conflictos visuales en distintos modelos de teléfono.

## 2.9.29
- **Pausa automática en reproductores y editor de momentos**: Al minimizar la app o apagar la pantalla, se pausan de inmediato los videos en pantalla completa, la música de fondo, el recortador de audio y las vistas previas del estudio de momentos.
- **Publicación de fotos con menor uso de memoria**: Se ajustó la resolución interna de trabajo al renderizar momentos con texto, stickers o dibujos y se añadió respaldo automático si un dispositivo de poca RAM se queda sin memoria.
- **Notas de voz sin toques accidentales**: Se bloqueó el doble inicio al tocar o deslizar rápido el botón de micrófono y ahora se muestra un aviso claro cuando una nota dura menos de 1 segundo o supera el límite de tamaño.
- **Compartir pantalla y llamadas más estables**: El inicio de pantalla compartida espera la confirmación real del servicio en primer plano y se liberan por completo los recursos nativos de WebRTC al cerrar la app.
- **Enlaces y compartición externa más seguros**: Los enlaces en chats y perfil validan el esquema web y avisan si no hay navegador disponible, mientras que compartir fotos, videos y documentos adjunta permisos `ClipData` completos y manejo seguro de errores.

## 2.9.28
- **Botón de contacto por correo corregido**: Se agregó la declaración de visibilidad de correo en el manifiesto para que **Escribir al desarrollador** abra directamente tu app de correo en Android 11 y superiores.
- **APK Release más ligero con R8 activo**: Se habilitó la optimización de código y recursos en compilaciones de lanzamiento manteniendo los nombres de diagnóstico para lograr descargas y actualizaciones más rápidas.
- **Limpieza de compilación y tema base**: Se retiró el plugin KSP sin uso, se sincronizó el nombre del tema base con FamiChat y se actualizaron las lecturas de Gradle para compatibilidad total con Configuration Cache.

## 2.9.27
- **Foto real en llamadas activas, burbuja y PiP**: La pantalla de llamada en curso, la miniatura flotante y el modo Picture-in-Picture ahora muestran la foto de perfil del contacto (o sus iniciales si no tiene foto).
- **Cámara y pantalla compartida más precisas**: Compartir pantalla ya no reactiva tu cámara automáticamente al terminar si la habías apagado, y el botón de compartir pantalla solo aparece cuando hay video local disponible.
- **Pausa automática de audio al salir de la app**: Al minimizar FamiChat, se detiene la reproducción de notas de voz y se pausa automáticamente cualquier grabación activa para liberar el micrófono sin perder lo grabado.
- **Limpieza de notificaciones al cambiar de perfil**: Al cerrar sesión o cambiar de perfil familiar en un mismo teléfono, se limpian las notificaciones visibles y su historial en memoria.
- **Fondos personalizados y sonido de envío más confiables**: Si falta el archivo local de un fondo de galería vuelve automáticamente al fondo clásico; además se precarga el sonido de envío en modo notificaciones y se valida la sesión antes de rechazar llamadas desde la barra.

## 2.9.26
- **Llamadas desde notificación sin bloqueo biométrico**: Al contestar una llamada entrante desde la barra de notificaciones con el bloqueo biométrico activado, la llamada abre directamente sin quedar bloqueada; la biometría vuelve a proteger la app al terminar la llamada.
- **Foto de perfil real en llamadas entrantes**: La pantalla de llamada entrante muestra ahora la foto de perfil de quien te llama (o sus iniciales si no tiene foto).
- **Llamadas más confiables y notificaciones precisas**: Si falla la conexión inicial al contestar una llamada, se restaura correctamente el estado y se muestra un aviso claro; además, en segundo plano solo se muestra notificación de llamada si corresponde a tu perfil y la confirmación de entrega de mensajes espera de forma segura a la sesión activa.
- **Avisos fijados filtrados correctamente**: La tarjeta de avisos fijados en *Novedades* muestra únicamente notas realmente marcadas como fijadas.
- **Mensajes temporales al día y estados reales**: Los mensajes con expiración automática se limpian periódicamente mientras usas la app, y las ubicaciones o encuestas pasan a doble palomita solo tras entrega real.
- **Validación al guardar foto de miembro y limpieza de fondos**: El panel de administración avisa claramente si no pudo procesar una foto nueva de perfil; al cambiar o quitar el fondo de un chat se eliminan los archivos anteriores no usados.
- **Mejor rendimiento en segundo plano**: Reducción de recálculos innecesarios al actualizar estados de conexión y listas de chats.

## 2.9.25
- **Foto de perfil en pantalla completa**: En la pantalla de información de cada familiar o grupo, ahora puedes tocar su foto de perfil para abrirla en tamaño completo con zoom.
- **Imagen de galería como fondo del chat**: Desde los 3 puntitos del chat o en *Ajustes del chat → Fondo del chat*, ahora puedes elegir una foto de tu galería como fondo personalizado para cada conversación y quitarla cuando quieras.

## 2.9.24
- **Notificaciones sin mensajes duplicados**: Se agregó control por identificador único de mensaje (`messageId`) para evitar que los mensajes nuevos se muestren repetidos en la barra de notificaciones cuando coinciden el aviso Push de Firebase y los escuchadores en segundo plano.

## 2.9.23
- **Guardado seguro de perfil y foto**: El interruptor de conexión/última vez solo se actualiza en tu perfil cuando la nube confirma que los cambios y la foto se guardaron correctamente.
- **Permisos, diálogos y bloqueo biométrico**: Al abrir galería, cámara, tono, navegador o permisos del sistema ya no vuelve a saltar el bloqueo biométrico al regresar a la app; además, los diálogos de edición de miembros y grupos conservan correctamente tu selección mientras llegan actualizaciones en vivo.
- **Confirmación y permisos reales al eliminar**: Al borrar mensajes para todos o elementos de compras, agenda y notas se valida primero quién tiene permiso, evitando errores silenciosos y pidiendo confirmación cuando corresponde.
- **Llamadas, notificaciones e instalador de actualizaciones**: Contestar una videollamada desde la notificación solicita también permiso de cámara; finalizar pantalla compartida restaura tu calidad de cámara; las confirmaciones de lectura se actualizan siempre al cambiar de chat; puedes compartir desde otras apps incluso a chats directos aún no iniciados; y el instalador automático tras otorgar el permiso espera a terminar la verificación del APK.
- **Buscador limpio y menú simplificado**: Se ocultaron los metadatos internos de respuestas a momentos en el buscador global y se retiró la función de mensajes favoritos.

## 2.9.22
- **Vinculación automática de teléfonos familiares**: Reintento automático y más tiempo de espera al registrar el dispositivo de cada familiar para evitar que queden marcados como *Sin dispositivo vinculado*.
- **Liberación limpia de cuentas**: Al cambiar de perfil se limpia el enlace previo de cuenta en perfiles no administradores, y en el *Panel de Administración → Miembros* ahora puedes ver y liberar cuentas vinculadas sin teléfono para desbloquear cambios de foto o perfil al instante.

## 2.9.21
- **Corrección al guardar foto de perfil**: Optimización automática de avatares a un tamaño ligero (hasta 512 px y ~140 KB) para subir fotos de perfil sin errores incluso con datos móviles lentos o imágenes de alta resolución.
- **Sincronización y mensajes claros en Mi perfil**: Reparación automática de permisos de cuenta al actualizar el perfil e indicación exacta si ocurre un problema de permisos o imagen inválida.

## 2.9.20
- **Contestar o rechazar llamadas desde la barra de notificaciones**: Las notificaciones de llamada entrante muestran los botones directos **Contestar** y **Rechazar** sin tener que abrir primero el chat.
- **Privacidad de notificaciones en pantalla bloqueada**: Nuevo ajuste en Notificaciones para ocultar remitente y texto cuando el teléfono está bloqueado (muestra solo un aviso privado genérico).
- **Compartir pantalla en videollamadas**: Botón **Pantalla** durante videollamadas para transmitir tu pantalla en tiempo real tras tu confirmación.
- **Bloqueo biométrico en Ajustes**: Protege el acceso a la aplicación con tu huella, rostro o PIN del dispositivo al abrir o volver de segundo plano.
- **Mensajes temporales por chat**: Configura en cada chat (Desactivado, 24 horas o 7 días) cuándo ocultar automáticamente mensajes vencidos en el dispositivo.
- **Compartir hacia FamiChat desde otras apps**: Comparte enlaces, textos, fotos, videos o documentos desde cualquier aplicación directamente a un chat familiar.
- **Pausa y reanudación en notas de voz**: Pausa y continúa la grabación de notas de voz antes de enviarlas, manteniendo el selector de velocidad 1x / 1.5x / 2x al reproducir.
- **Buscador global de mensajes y Mensajes destacados**: Busca texto dentro de cualquier chat desde la pestaña Chats y guarda o consulta mensajes destacados con estrella desde el menú superior.

## 2.9.19
- Acciones rápidas directamente desde la barra de notificaciones (estilo WhatsApp / Telegram):
  - **Responder**: Ahora puedes escribir y enviar respuestas de texto directamente desde la notificación sin abrir la aplicación; la notificación muestra tu respuesta enviada al instante.
  - **Marcar como leído**: Marca los mensajes recibidos de ese chat como leídos en la nube y limpia la notificación en un toque.
  - **Silenciar**: Silencia las notificaciones de ese chat al instante y cierra la notificación sin necesidad de entrar a la conversación.

## 2.9.18
- Aislamiento total bidireccional (Opción 3) para perfiles privados:
  - Los perfiles marcados como aislados ya nunca aparecen en la pantalla pública «¿Quién eres?» de ningún dispositivo familiar.
  - Cada perfil aislado cuenta ahora con su propia **clave privada de 6 caracteres** visible desde Panel de Administración → Miembros (con botón de copiar en un toque).
  - Al ingresar esa clave en «Entrar con clave privada», el dispositivo queda bloqueado exclusivamente en modo privado para ese contacto: no ve la pestaña Grupos, no tiene opción «Cambiar de perfil», no muestra el conteo familiar y solo se comunica con el administrador asignado.
  - En el editor de miembros del Panel de Administración, la opción «Perfil aislado (solo un administrador)» ahora aparece destacada en la parte superior justo debajo del rol familiar, junto con etiquetas claras para distinguir perfiles aislados de perfiles familiares visibles para todos.

## 2.9.17
- Corrección definitiva de pruebas y conexión TURN en redes IPv6/4G/5G:
  - El probador de conectividad TURN ahora ignora direcciones IPv6 bloqueadas (`100::1` / RFC 6666), prioriza IPv4 y prueba automáticamente puertos `:443` y TLS antes que `:80`, evitando falsos errores por tiempo agotado.
  - Se actualiza automáticamente la configuración heredada de `openrelay.metered.ca:80` hacia `:443` y `turns:openrelay.metered.ca:443?transport=tcp`.
- Diagnóstico inmediato de permisos de administrador en Firestore:
  - Tanto en Panel de Administración como en Ajustes → Diagnóstico ahora aparece de inmediato un aviso claro cuando el UID actual de tu sesión no está registrado en `ownerUid`/`adminUids` en Firestore, mostrando el ID de familia y botones de 1 toque para copiar tu UID y actualizar el documento en Firebase Console (`famichat-prod`).
  - Se corrigió el reporte de errores al eliminar miembros o crear/borrar grupos cuando Firestore rechaza por permisos o falta de red.

## 2.9.16
- Optimización de conectividad en llamadas TURN (4G/5G / redes estrictas):
  - Se cambió el puerto predeterminado del servidor TURN público de `80` a `443` (`turn:openrelay.metered.ca:443`), evitando bloqueos o rechazos de conexión en redes móviles o firewalls estrictos que filtran el puerto 80.

## 2.9.15
- Sincronización de permisos administrativos y mensajes de diagnóstico en Firestore:
  - Se agregaron verificaciones previas de seguridad para administradores y mensajes claros en el Panel de Administración al guardar perfiles.

## 2.9.14
- Diagnóstico directo de permisos administrativos en la nube:
  - En Ajustes → Diagnóstico → Ver detalles técnicos ahora puedes ver tu UID de sesión, comprobar si coincide con el propietario (`ownerUid`) o `adminUids` en Firestore y copiar tu UID con un toque.
  - Al guardar perfiles en el Panel de Administración, si Firestore devuelve permiso denegado, la app indica exactamente si el UID de sesión difiere de `ownerUid`/`adminUids` o si falta publicar las reglas en `famichat-prod`.

## 2.9.13
- Corrección al crear o editar perfiles desde el Panel de Administración:
  - Los perfiles normales ya no envían el campo de aislamiento vacío en la nube, permitiendo guardar nuevos miembros sin bloqueos por reglas previas ni afectar ediciones de otros administradores.
  - Mensajes de diagnóstico claros si falta publicar las reglas actualizadas en Firebase Console o si hay un problema de red o permisos.

## 2.9.12
- Blindaje total de perfiles aislados frente a otros administradores:
  - Si agregas un segundo administrador en la familia, los perfiles aislados quedan ocultos también en su Panel de Administrador.
  - Solo el administrador principal que creó la familia (propietario original) o el administrador asignado pueden ver, crear, editar, liberar el dispositivo o eliminar un perfil aislado, tanto en la aplicación como en las reglas de seguridad de Firestore.

## 2.9.11
- Nuevo modo «Perfil aislado (solo un administrador)»:
  - Desde el Panel de Administrador ahora puedes marcar cualquier perfil normal para que solo pueda comunicarse y verse únicamente con un administrador específico (por ejemplo, José Manuel).
  - Al abrir la app por primera vez con el código familiar, la persona sigue viendo todos los perfiles para elegir el suyo; al entrar, el cambio de perfil queda protegido por la clave de cambio.
  - Chats, grupos, llamadas, notificaciones push, tablero y Momentos respetan el aislamiento mutuo: ni el perfil aislado ve ni recibe actividad del resto de la familia, ni los demás miembros (incluidos otros administradores) pueden verlo a él.

## 2.9.10
- Corrección definitiva y diagnóstico real del registro de notificaciones push en segundo plano:
  - Se refinaron las reglas de Firestore (`firestore.rules`) para permitir de forma segura que cualquier familiar verificado guarde o actualice su token FCM (`fcmTokens`) tras reinstalar la app, manteniendo protegidos el nombre, rol y datos del perfil.
  - La sincronización push ahora verifica en el servidor de Firestore (`Source.SERVER`) que el token del dispositivo esté guardado realmente y muestra el error exacto si falta publicar las reglas en Firebase Console.
  - En Ajustes → Diagnóstico ahora puedes ver en tiempo real si el «Token Push guardado en la nube» está sincronizado en Firestore y pulsar «Sincronizar token Push ahora» en cualquier momento.

## 2.9.9
- Restauración de notificaciones push en segundo plano tras reinstalar desde APK:
  - Se actualizaron las reglas de seguridad en la nube para permitir que los miembros legítimos de la familia actualicen su token FCM y perfil de dispositivo tras reinstalar la aplicación (cuando cambia el identificador anónimo del sistema), asegurando que los mensajes sigan llegando al instante incluso con la app cerrada o minimizada.

## 2.9.8
- Corrección de volumen y reproducción del sonido al enviar mensajes:
  - Se reemplazó el tono breve de sistema por un audio WAV precargado (`SoundPool`) claramente audible que utiliza el canal de Multimedia o Notificaciones según tu volumen activo, sin cortes al iniciar y respetando siempre el modo silencio, vibración y llamadas en curso.

## 2.9.7
- Mejoras de comodidad al escribir y enviar mensajes en el chat:
  - Se aumentó ligeramente el tamaño de la letra al redactar en el cuadro de mensaje del chat (`17 sp`) para leer lo que escribes con mayor facilidad sin afectar el resto de la aplicación.
  - Nuevo sonido corto y suave al enviar mensajes, audios, fotos, videos, documentos, ubicaciones o encuestas, respetando automáticamente el modo silencio, vibración o llamadas activas.

## 2.9.6
- Corrección urgente del cierre inmediato al abrir detectado en la versión 2.9.5:
  - Se desactivó la reducción agresiva de código y recursos en la compilación de lanzamiento (que había vuelto a activarse en la 2.9.5 y recortaba componentes necesarios al iniciar), restaurando el arranque inmediato y estable sin afectar nada de lo que ya funcionaba.
  - Se mantienen intactas todas las mejoras de seguridad, privacidad y manejo de sesión.

## 2.9.5
- Seguridad, privacidad y estabilidad reforzadas en toda la aplicación:
  - Cifrado con sal aleatoria (SHA-256) para las claves PIN en la nube y bloqueo estricto de suplantación o edición no autorizada de mensajes, llamadas y perfiles en Firestore.
  - Respeto estricto de la privacidad en Momentos privados: solo los familiares seleccionados pueden descargar y visualizar cada estado restringido.
  - Eliminación completa de permisos amplios de galería (`READ_MEDIA_*` y almacenamiento): fotos y videos se eligen con el selector seguro del sistema sin pedir acceso a toda tu biblioteca.
  - Protección de bloqueo real en segundo plano: no se envían confirmaciones de lectura/entrega ni notificaciones de contactos bloqueados, y las ubicaciones en vivo actualizan su vencimiento automáticamente.
  - Mejor manejo de sesión al cerrar cuenta, limpieza de fragmentos en la nube al borrar o cancelar archivos, liberación de reproductores de audio/video y menor tamaño de instalación.

## 2.9.4
- Refuerzo integral de seguridad, permisos y estabilidad en toda la aplicación:
  - Protección estricta en la nube para limitar cambios de configuración familiar, claves PIN, repositorio de actualizaciones y gestión de perfiles únicamente al propietario y administradores autorizados.
  - Verificación más estricta de paquetes de actualización mediante HTTPS confiable antes de habilitar la instalación y bloqueo de enlaces inseguros o direcciones internas en vistas previas de enlaces.
  - Protección reforzada de las claves PIN locales con cifrado SHA-256 y pausa temporal automática tras 5 intentos fallidos.
  - Mayor estabilidad al iniciar y cerrar llamadas o videollamadas con manejo claro de errores de red, notificaciones más rápidas al abrir conversaciones y caché aislada por identificador completo para evitar cruces en documentos y videos.

## 2.9.3
- Corrección integral de estabilidad, privacidad y experiencia de uso:
  - Bloqueo real y persistente de contactos en chats directos: se guarda por perfil activo, impide enviar o recibir llamadas/mensajes directos hasta desbloquear y silencia notificaciones entrantes del contacto bloqueado.
  - Arranque y sincronización en segundo plano más confiables al reiniciar el teléfono o actualizar la aplicación, esperando a que la sesión se restaure antes de detener el servicio.
  - Limpieza completa al eliminar mensajes para todos: borra contenido multimedia, fragmentos en la nube y detiene al instante cualquier ubicación en tiempo real activa.
  - Manejo seguro al ocultar mensajes «para ti» sin reportar errores falsos cuando un mensaje ya no existe en la nube.
  - Validación al iniciar llamadas cuando falla la red, evitando que la pantalla se quede trabada en «Llamando...».
  - Límites exactos de zoom en el visor de fotos y en Momentos según las proporciones reales de la imagen, evitando exponer bordes oscuros al deslizar.
  - Notificaciones agrupadas por conversación para mostrar varios mensajes recientes sin que el nuevo tape los anteriores.
  - Estado claro en Ajustes → Actualizaciones diferenciando cuando aún no se verifica o cuando hubo un error de red.

## 2.9.2
- Corrección de desplazamiento al hacer zoom en fotos:
  - Al ampliar una imagen en el visor a pantalla completa, el movimiento y arrastre ahora está limitado a los bordes de la foto para evitar que se desplace demasiado y deje ver el fondo oscuro.

## 2.9.1
- Mejoras en el visor de fotos a pantalla completa:
  - La barra superior con la flecha para regresar y el menú de tres puntitos inicia oculta y aparece o se oculta suavemente al tocar la imagen.
  - Al tocar la imagen ya no se sale al chat: ahora puedes hacer zoom con dos dedos (pellizcar), moverte libremente por la foto ampliada o dar doble toque para acercar/alejar, y la imagen se muestra en su tamaño y proporción original completa.

## 2.9.0
- Visor de fotos y videos a pantalla completa más limpio:
  - Se reemplazó la «X» por una flecha hacia la izquierda en la esquina superior izquierda para regresar.
  - Las opciones «Guardar en galería» y «Compartir» ahora se encuentran dentro del menú de tres puntitos en la esquina superior derecha, dejando la parte inferior libre para apreciar toda la imagen o video.

## 2.8.99
- Mejoras en fotos, videos y menú de mensajes en el chat:
  - Mantener presionada cualquier foto, video, documento, ubicación, enlace o encuesta en el chat abre directamente el menú de opciones (eliminar, responder, reenviar, fijar, etc.), mientras que un toque rápido abre el contenido como de costumbre.
  - El visor de imágenes y videos a pantalla completa ahora respeta la barra de estado y la barra de gestos o navegación de Android, mostrando por completo los botones «Guardar en galería» y «Compartir» sin recortarse ni partir texto en dos líneas.

## 2.8.98
- Corrección de escritura y mayúsculas automáticas en toda la aplicación:
  - Los chats familiares, búsqueda en conversaciones, pies de foto o video, respuestas rápidas, encuestas, textos de Momentos y avisos del tablón ahora activan mayúscula automática al iniciar el texto, después de punto o signos de cierre y con autocorrección del teclado.
  - Los campos de nombres propios (apodo de perfil, nombre y rol de familiares, nombres de familia y títulos de grupos) activan mayúscula automática al inicio de cada palabra.
  - El código de invitación familiar mantiene mayúsculas continuas para facilitar su captura.

## 2.8.97
- Correcciones clave de estabilidad, permisos y respaldo tras reinstalar o cambiar de teléfono:
  - Compartir videos a otras aplicaciones funciona ahora sin errores y muestra un aviso claro si un archivo no está disponible.
  - Abrir por primera vez un chat directo recién creado espera suavemente a que cargue sin regresar de golpe a la pantalla principal.
  - Las videollamadas sin permiso de cámara ya no se quedan pegadas en «Iniciando...»: continúan con tu audio en vivo y te avisan si intentas activar la cámara.
  - Los perfiles de Administrador pueden recuperar el control completo en la nube (cambiar claves, repositorio de actualizaciones y sincronización familiar) incluso después de reinstalar la aplicación o entrar desde otro teléfono.
  - Exclusión automática de identificadores locales en copias de seguridad de Android para evitar conflictos al cambiar de dispositivo.
  - Limpieza periódica automática de cachés antiguos de audios, fotos, documentos y videos, y desplazamiento vertical en diálogos de formularios para pantallas pequeñas.

## 2.8.96
- Mejoras de estabilidad en llamadas, notificaciones y arranque tras reiniciar el teléfono:
  - Reconexión automática bidireccional en llamadas y videollamadas cuando cualquiera de los dos familiares cambia de Wi-Fi a datos móviles o sufre un microcorte de red.
  - Estado y cronómetro exactos en llamadas: muestra «Conectando audio/video...» al contestar y comienza a contar la duración únicamente cuando el audio o video real ya está conectado.
  - Limpieza inmediata de la notificación de llamada entrante al contestar, rechazar, colgar o abrir la aplicación desde el ícono principal.
  - Manejo silencioso de cierres simultáneos en llamadas cuando ambos familiares cuelgan al mismo tiempo.
  - Respaldo automático y aviso de reactivación para el servicio en tiempo real al reiniciar teléfonos con Android 15 o superior.

## 2.8.95
- Correcciones de compatibilidad, seguridad y acabado final antes de compartir:
  - Compatibilidad garantizada de Picture-in-Picture en todas las versiones de Android compatibles y transiciones más fluidas en Android 12 o superior.
  - Manejo seguro de orientación de fotos mediante AndroidX ExifInterface al enviar imágenes y crear momentos.
  - Ícono adaptable monocromático para integrarse con los temas de pantalla en Android 13–16 y limpieza de recursos sin usar para un APK más ligero.

## 2.8.94
- Control y guía de ahorro de batería para notificaciones y llamadas sin interrupciones:
  - Nueva tarjeta de estado en **Ajustes → Notificaciones** y en **Diagnóstico** que detecta si Android está restringiendo a FamiChat en segundo plano, con botón directo para permitir **«Sin restricciones de batería»** y recomendaciones específicas según la marca del teléfono (Xiaomi, Samsung, Motorola, Huawei, etc.).
- Configuración guiada y prueba de servidor TURN propio (llamadas 4G/5G más estables):
  - En **Ajustes → Diagnóstico**, ahora puedes ver si estás usando OpenRelay público o un servidor TURN propio, abrir una guía paso a paso, aplicar plantillas rápidas (**Metered** / **Coturn**), copiar tus datos y usar **«Probar conexión TURN»** antes de guardar.
  - Validación automática de direcciones TURN y credenciales para evitar errores al configurar llamadas en redes móviles.

## 2.8.93
- Picture-in-Picture (ventana flotante de Android) mejorado para videollamadas:
  - Transición automática fluida al salir de FamiChat por gestos o con el botón de inicio en Android 12 o superior, manteniendo la videollamada flotando sobre otras apps.
  - Nuevos botones rápidos de **Silenciar** y **Colgar** directamente en la ventanita flotante del sistema Android.
  - En llamadas solo de voz se conserva únicamente la notificación discreta en la barra superior al salir de la app para no estorbar la pantalla.

## 2.8.92
- Modo flotante y navegación durante llamadas y videollamadas:
  - Al presionar Atrás o el nuevo botón de minimizar en la videollamada o llamada de voz, la conversación se reduce a una ventana flotante arrastrable con video en vivo o indicador compacto, permitiéndote navegar por los chats y toda la app sin colgar. Toca la ventana flotante en cualquier momento para regresar a pantalla completa.
- Estabilidad de conexión y audio continuo sin cortes:
  - Se agregó retención activa de energía y red (WakeLock y WifiLock) junto con reconexión automática continua (ICE) para evitar que la llamada se corte o se quede sin audio tras varios minutos.
  - El cuadrito de video local ahora inicia de inmediato y sincroniza la cámara sin pantallas negras ni retrasos al contestar.
  - Compatible con el modo Picture-in-Picture (ventana en pantalla) del sistema Android al salir de la aplicación.

## 2.8.91
- Indicador temporal de fecha al desplazarse por el chat:
  - Al subir o bajar por conversaciones largas, aparece debajo del encabezado una píldora flotante con la fecha de los mensajes visibles en ese momento (**Hoy**, **Ayer**, **Viernes**, **24 nov**, etc.) que se actualiza automáticamente conforme cambias de día.
  - Permanece visible solo un par de segundos al detener el desplazamiento y luego se desvanece suavemente para no tapar la lectura.

## 2.8.90
- Renovación de la pestaña **Momentos** (antes Novedades):
  - Nuevo nombre **Momentos** tanto en la barra inferior como en el encabezado superior, junto con el nuevo ícono circular de destellos adaptado para estado activo e inactivo.
  - Tus publicaciones ahora muestran **Mi momento**, los subtítulos se organizan en **Recientes**, **Sin ver** y **Vistos**, y las respuestas o avisos relacionados usan **Momento** de forma uniforme.

## 2.8.89
- Encabezados de fecha y agrupación cronológica en los chats:
  - Los mensajes ahora se ordenan cronológicamente y se agrupan por día con encabezados claros y legibles sobre las conversaciones (**Hoy**, **Ayer**, día de la semana durante los últimos días como **Viernes**, y fecha corta como **24 nov** o **24 nov 2025** para mensajes anteriores).
  - Diseño discreto y adaptable al tema claro, oscuro y fondos de chat personalizados, respetando el aviso de mensajes sin leer y las transiciones del teclado.

## 2.8.88
- Refuerzo de Firebase Cloud Messaging y configuración del sistema para notificaciones con la app cerrada o en segundo plano:
  - Inicialización automática de los canales de notificaciones al arrancar cualquier proceso de la aplicación y configuración completa de iconos, color y canal predeterminado de FCM.
  - Declaración explícita de permisos de activación en segundo plano (`WAKE_LOCK` y `VIBRATE`) y continuidad del servicio de mensajería en el manifiesto.
  - Actualización en vivo del estado del permiso de notificaciones al regresar desde Ajustes del teléfono.

## 2.8.87
- Corrección en notificaciones al tener la aplicación cerrada o minimizada:
  - Las alertas push ahora muestran la notificación de inmediato en pantalla antes de confirmar la entrega en segundo plano, evitando retrasos o bloqueos cuando el teléfono está en ahorro de batería.
  - Se corrigió el registro del dispositivo en la nube para validar y reparar automáticamente el token de avisos tras liberar perfiles, reiniciar el teléfono o instalar una actualización.
  - Se reforzó la verificación automática en segundo plano al minimizar la aplicación para que no se pierda ningún mensaje ni llamada familiar.

## 2.8.86
- Protección de perfil por dispositivo único:
  - Cada perfil familiar ahora queda vinculado al teléfono donde se abre para proteger la privacidad de sus chats y evita que otro integrante entre por error desde otro celular mostrando el aviso **"En uso"**.
  - Si un familiar cambia de teléfono o reinstala la aplicación, el administrador puede liberar su perfil con el nuevo botón **Liberar** desde **Panel de Administración → Miembros**.
  - El perfil de administrador sigue protegible con su PIN maestro para poder recuperarse desde cualquier dispositivo.

## 2.8.85
- Texto más limpio en chats y grupos sin conversaciones previas:
  - Se reemplazó «Toca para saludar» por **«Sin mensajes aún»** tanto en grupos como en chats individuales al iniciar sesión por primera vez o tras limpiar datos.

## 2.8.84
- Nueva «Guía rápida para la familia» en Ajustes y menú sin duplicados:
  - Se agregó una guía práctica con preguntas frecuentes sobre notificaciones, perfiles familiares, estados con música, llamadas y actualizaciones.
  - Se dejó el apartado «Licencias de código abierto» únicamente dentro de **Acerca de FamiChat** para evitar opciones repetidas en Ajustes.

## 2.8.83
- Menú de Ajustes y Acerca de FamiChat más limpio y sin duplicados:
  - Se eliminó la opción repetida «Novedades de esta versión» del menú principal de Ajustes y de «Acerca de FamiChat».
  - Ahora «Novedades de esta versión» se encuentra únicamente dentro de **Actualizaciones**.

## 2.8.82
- Nueva pantalla «Acerca de FamiChat» en Ajustes:
  - Presentación de la aplicación con logo, lema familiar y versión instalada.
  - Historia y créditos del desarrollador José Manuel Martínez Ayala.
  - Resumen claro de privacidad y compromiso familiar (acceso por invitación, sin anuncios ni rastreo).
  - Contacto directo por correo con el desarrollador y accesos rápidos a «Qué hay de nuevo» y «Licencias».

## 2.8.81
- Mejoras de estabilidad y notificaciones en estados:
  - Las notificaciones push al responder un estado ahora muestran únicamente el mensaje limpio sin texto técnico interno.
  - Mayor protección al guardar estados de video con música y stickers para evitar pérdida de metadatos, además de limpieza técnica general y formato numérico regional consistente en descargas.

## 2.8.80
- Ondas de música animadas y de colores en el reproductor de estados:
  - Las ondas que aparecen después de la hora junto a la canción en el visor de estados ahora tienen movimiento continuo y transición fluida de colores, conservando exactamente su tamaño original.

## 2.8.79
- Hora de publicación en formato de 24 horas para estados:
  - Tanto en la pestaña Novedades como en el reproductor de estado, la hora de publicación se muestra en formato de 24 horas (ej. `16:51` o `Ayer 17:58`), sin incluir la palabra "hoy" ni "a. m." / "p. m.".

## 2.8.78
- Ajuste en formato de tiempos de estado:
  - Se eliminó el prefijo «hace» de los tiempos relativos en los estados publicados (ahora muestran directamente `30 min`, `3 h` o `1 d`).

## 2.8.77
- Tiempos relativos en estados y control de música en segundo plano:
  - Los estados publicados ahora muestran su antigüedad en formato relativo (ej. `hace 30 min`, `hace 3 h`, `hace 1 d`) en lugar de hora fija.
  - Al minimizar la aplicación mientras se reproduce un estado con música, la reproducción se pausa automáticamente y se reanuda al volver a abrirla.

## 2.8.76
- Respuestas a estados con tarjeta visual en el chat:
  - Al responder un estado de foto, video o texto, la burbuja del chat muestra la tarjeta citada con la barra lateral, el encabezado («Tú • Estado» para el dueño del estado y «Nombre • Estado» para quien responde), el tipo y duración del estado, la miniatura cuadrada a la derecha y tu mensaje debajo.

## 2.8.75
- Nuevo panel inferior oscuro para «Visto por»:
  - Al tocar «Visto por» en tus estados se desliza desde abajo un panel oscuro con encabezado «Visto por X», acciones rápidas para guardar (en fotos/videos), eliminar o cerrar, contador de visualizaciones y botón directo de chat en cada familiar para escribirle al instante.

## 2.8.74
- Encabezado compacto y limpio al ver estados publicados:
  - Nueva barra superior con degradado suave, flecha de regreso a la izquierda junto al avatar y menú de tres puntos (`⋮`) a la derecha, sin botón de silencio ni `X` en la barra superior.
  - El tiempo y la canción se muestran integrados en una sola línea compacta debajo del nombre, y la opción «Silenciar / Activar sonido» queda organizada dentro del menú `⋮`.

## 2.8.73
- Visor de estados publicados completamente limpio:
  - La barra de ondas y el selector de fragmento se muestran únicamente al crear el estado para elegir la parte de la canción.
  - Una vez publicado el estado, al abrirlo ya no aparecen ondas, recuadros ni barras de reproducción en la parte inferior.

## 2.8.72
- Selector deslizable por toda la barra de ondas al elegir música para un estado:
  - Ahora el recuadro blanco con las ondas y el relleno verde se desliza suavemente de extremo a extremo por toda la línea para elegir exactamente qué fragmento de la canción usar en tu estado (por defecto 15 s desplazables, con opción de cambiar entre 10 s, 15 s y 30 s).

## 2.8.71
- Diseño minimalista de barra de ondas al crear y reproducir estados:
  - Al elegir música para un estado, el recortador ahora muestra únicamente la barra compacta de ondas (con reproducción automática en bucle y recuadro blanco animado en verde al deslizar) y un botón «OK» con el estilo de FamiChat, sin botones de reproductor ni controles extra.
  - En el visor al reproducir estados con música o video se mantiene exclusivamente la barra de ondas animada, eliminando el botón de pausa/reproducir y el contador de tiempo.

## 2.8.70
- Nuevo diseño interactivo de reproducción en el visor de estados:
  - Barra inferior de reproducción con botón de Pausa/Reproducir, pista verde deslizable con indicador de tiempo (`0:00 / 0:30`) y control táctil para adelantar o retroceder el estado en cualquier momento.
  - Nueva onda de audio animada con marco iluminado en verde al reproducir estados con música o video, sincronizada en tiempo real con el audio y el video.

## 2.8.69
- Límite máximo estricto de 30 segundos en todos los estados (Texto, Foto y Video):
  - Los estados de video ahora tienen un límite máximo de 30 segundos tanto al elegir de la galería o grabar desde la cámara como al publicar y reproducir.
  - Los estados de texto y foto mantienen un máximo de 30 segundos incluso con música seleccionada (y 6 segundos sin música).

## 2.8.68
- Mejoras de estabilidad y precisión al publicar y ver estados:
  - Los estados de Texto creados solo con capas de texto, stickers o dibujo libre (sin comentario inferior) ahora se publican correctamente sin errores de permiso.
  - Los textos, stickers y trazos sobre fotos horizontales o recortadas se guardan exactamente en la posición y tamaño que ves al editarlos.
  - Al reintentar el envío de varias fotos o videos tras una falla de red, los elementos que ya se subieron no se vuelven a duplicar.
  - Si el permiso de cámara fue denegado de forma permanente, aparece un botón directo «Abrir Ajustes» para habilitarlo al instante.
  - Los estados de foto o texto con música ajustan automáticamente su duración en pantalla al fragmento musical elegido.

## 2.8.67
- Corrección al buscar actualizaciones con la aplicación minimizada:
  - Al presionar manualmente «Buscar actualizaciones», ahora siempre se realiza una consulta en tiempo real sin reutilizar resultados recientes en memoria, permitiendo detectar nuevas versiones al instante sin necesidad de cerrar y volver a abrir la aplicación.

## 2.8.66
- Unificación completa para crear estados de Texto, Foto y Video con el mismo estudio creativo:
  - Los estados de Texto ahora comparten el mismo botón circular de cierre, herramientas laterales (Texto, Sticker, Música con recortador de 30 s y Dibujo), selección de color de fondo, barra inferior compacta de una línea con menciones `@`, selector de audiencia («Toda la familia» o «Personas concretas») y botón azul de envío.
  - Al ver un estado de texto se muestran sus textos con estilo, stickers, dibujos, música recortada y comentarios.

## 2.8.65
- Ajuste visual en la barra inferior de publicar estado: el campo «Añade un comentario…» ahora es una píldora compacta de una sola línea (`46 dp`) con márgenes más estilizados.

## 2.8.64
- Mejora de contraste y visibilidad en la pantalla de editar estado: los botones circulares flotantes (cerrar, Texto, Sticker, Música y Dibujo) ahora cuentan con fondo oscuro translúcido, borde definido y etiquetas en píldora oscura con sombra para distinguirse claramente incluso sobre fotos o fondos muy claros.

## 2.8.63
- Ajuste visual en la pantalla de publicar estado: el botón azul de envío ahora tiene un tamaño más equilibrado (`48 dp`) alineado con el selector de audiencia inferior.
- Corrección en el buscador de música para estados: al buscar una canción o cambiar de categoría después de bajar en la lista, los resultados regresan automáticamente al inicio de la lista.

## 2.8.62
- Nuevo estudio creativo a pantalla completa para estados con foto o video:
  - Barra lateral derecha con acceso rápido a Texto (4 estilos, alineación, 8 colores y fondo), Stickers (Emojis por categorías con buscador + hora, fecha y etiqueta "Familia"), Música en línea con recortador de hasta 30 segundos y Dibujo libre (8 colores, 3 grosores, deshacer, rehacer, borrador y limpiar).
  - Gestos táctiles directos para mover, girar y escalar elementos con dos dedos, traer al frente al tocar y eliminar al arrastrar hacia la papelera inferior.
  - Nueva barra inferior de dos filas para añadir más fotos o videos al mismo estado, mencionar familiares con "@", elegir audiencia ("Toda la familia" o "Personas concretas") y publicar con el botón azul de envío.
  - Las fotos combinan tus textos, stickers y trazos en alta resolución y los videos conservan sus capas interactivas sin perder calidad.

## 2.8.61
- Corrección en la búsqueda de música para estados:
  - Al tocar la lupa superior, presionar buscar en el teclado o empezar a deslizar la lista, se ejecuta la búsqueda de inmediato, se libera el foco y se oculta el teclado automáticamente.
  - Al presionar el botón Atrás mientras el teclado está abierto dentro del selector de música, primero se oculta el teclado manteniéndote en la lista de canciones, y en el siguiente toque de Atrás se cierra el selector de música.

## 2.8.60
- Música en línea para tus estados (Texto, Foto y Video):
  - Nuevo botón musical (♪) al crear un estado que abre un selector con búsqueda en tiempo real («Buscar canciones»), categorías («Sugerencias», «Estado de ánimo», «Género», «Cumpleaños y familia» y «Favoritas»), carrusel destacado con portadas, vista previa de audio en vivo y estrellas de favoritos.
  - En estados de video, puedes silenciar o mantener el audio original del video con un toque al combinarlo con música.
  - Al ver cualquier estado con música, se muestra la etiqueta de la canción y comienza la reproducción automática con control rápido de silencio y pausa al mantener presionado.

## 2.8.59
- Mejoras en la pantalla «Publicar estado»:
  - Al elegir un video en la pestaña «Video», la vista previa inicia pausada en el primer cuadro (sin reproducirse sola en silencio) y comienza a reproducirse con sonido normal al presionar el botón central ▶.
  - Se ocultó la leyenda visual «Se borra en 24 horas» en las pantallas de Texto, Foto y Video manteniendo intacta la caducidad automática de 24 horas.

## 2.8.58
- Corrección en la pestaña «Video» al publicar estados para mostrar directamente los videos del carrete del teléfono:
  - Solicitud conjunta de permisos de fotos y videos desde la primera apertura para habilitar ambos carretes al instante.
  - Detección independiente del acceso a videos en Android 14+ para evitar que el acceso limitado a fotos bloquee la petición y oculte el botón «Permitir acceso a videos».
  - Consulta reforzada de videos recientes en todo el almacenamiento externo ordenados del más nuevo al más antiguo.

## 2.8.57
- Integración directa del carrete de fotos y videos en «Publicar estado»:
  - Al cambiar a la pestaña «Foto» o «Video», la aplicación solicita el permiso del sistema (una sola vez, con soporte de acceso total o fotos seleccionadas en Android 14+) y muestra de inmediato las miniaturas reales del teléfono junto a «Cámara» o «Grabar».
  - En «Foto», el selector «Recientes ⌄» permite filtrar por carpeta o álbum del dispositivo además de acceder al selector del sistema si se prefiere.
  - En «Video», se cargan directamente los videos recientes del teléfono con su duración real y aviso si superan el límite permitido de 5 MB.

## 2.8.56
- Rediseño completo de «Publicar estado» a pantalla completa (Texto, Foto y Video):
  - En Texto: escritura centrada directa sobre el color elegido, 6 colores con selector en anillo, contador en tiempo real, ajuste automático del tamaño de letra y botón «Publicar» integrado arriba.
  - En Foto y Video: galerías en cuadrícula oscura de 3 columnas con acceso rápido a cámara/grabación y selector del sistema, vistas previas a pantalla completa con campo tipo píldora «Añade un texto…» y reproductor de video en bucle silenciado con botón central para activar sonido o pausar.
  - Cuadros centrados adaptables al tema claro, oscuro o automático para descartar borrador, mostrar progreso real de subida con opción «Cancelar» y reintentar sin perder contenido si no hay conexión.

## 2.8.55
- Eliminación del destello blanco al navegar o dar retroceso en Modo oscuro: se sincronizó en vivo el fondo de la ventana Android con el tema aplicado (Modo claro, Modo oscuro o Sistema) y se reemplazó el fundido transparente de navegación por transiciones limpias sobre fondo sólido adaptable.
- Adaptación completa de «Info del contacto / grupo» (y sus hojas de fondo de chat, fotos compartidas y tonos) tanto al Modo oscuro como al Modo claro.

## 2.8.54
- El selector de perfiles («¿Quién eres?») ahora respeta automáticamente el tema aplicado en la aplicación (Modo claro, Modo oscuro o Tema del sistema), incluyendo tarjetas, fondos, insignias y barras del sistema.

## 2.8.53
- Corrección de seguridad en «Cambiar de perfil (Switch)»: ahora acepta únicamente la Clave de Switch configurada y ya no permite entrar con el PIN de administrador.

## 2.8.52
- Nuevo diseño integrado al buscar actualizaciones: al tocar «Buscar actualizaciones» la búsqueda se muestra directamente dentro de la misma fila con ícono giratorio, subtítulo en azul, indicador compacto y barra de progreso delgada, sin oscurecer toda la pantalla.
- Mejora visual en modo oscuro para los cuadros de actualización (fondo uniforme `#161B22` con borde sutil acorde a la estética de FamiChat).

## 2.8.51
- Conexión completa a la nueva base de datos de producción (`famichat-prod`) sin candado diario de escrituras (`RESOURCE_EXHAUSTED`), conservando todos los perfiles, chats, mensajes, notas, agenda y compras existentes.
- Actualización de reglas y disparadores de notificaciones en segundo plano hacia `famichat-prod`.

## 2.8.50
- Los dispositivos que ya estaban registrados en la familia ahora pueden cargar y mostrar los perfiles en modo solo lectura incluso si la base de datos alcanzó su límite diario de escrituras (`RESOURCE_EXHAUSTED`).
- Verificación directa al servidor al consultar las familias del dispositivo para evitar falsos vacíos por caché local.

## 2.8.49
- Reducción drástica del consumo diario de escrituras en Firestore (~80–90% menos): se limitó y agrupó en lotes la resincronización histórica al unirse nuevos dispositivos, se eliminó la sincronización repetida en el selector de perfiles y se espació el latido de estado «En línea» a cada 60 segundos.
- Diagnóstico más preciso cuando la base de datos de Firestore tiene activo el candado «Free Tier» (límite de 20,000 escrituras/día incluso con plan Blaze).

## 2.8.48
- Corrección definitiva del error «Tiempo de espera agotado al unirse a la familia» en instalaciones nuevas o al reinstalar: ahora se confirma correctamente la unión directa al servidor y se cargan de inmediato todos los perfiles creados por el administrador.
- Reducción importante de escrituras redundantes en la nube al abrir la app desde dispositivos ya conectados, protegiendo el límite diario gratuito de Firebase.
- Mensajes de diagnóstico más claros si el servidor reporta algún límite o bloqueo específico al descargar los perfiles familiares.

## 2.8.47
- Carga mucho más rápida de perfiles en instalaciones nuevas (para familiares que instalan por primera vez): se une directo a la familia y descarga los perfiles de inmediato en lugar de esperar escrituras previas o consultas vacías.
- Se corrigió el reinicio doble del observador de perfiles que podía dejar girando «Cargando perfiles...» durante demasiado tiempo.
- Si ocurre algún problema de red o de servidor al cargar perfiles, ahora se muestra el motivo exacto junto al botón «Reintentar» en lugar de girar sin aviso.

## 2.8.46
- Corrección urgente del cierre al abrir detectado en la 2.8.45 (se desactivó el recorte agresivo de R8 que eliminaba clases internas de DataStore/Firestore).
- Se conserva la compilación Release optimizada (`debuggable=false` con ART AOT y perfiles de arranque) y la misma firma para actualizar encima sin desinstalar.

## 2.8.45
- Compilación optimizada de lanzamiento (Release con R8 y optimización nativa de Android) manteniendo la misma firma para actualizar encima sin desinstalar.
- Reducción importante del tamaño de la app y del tiempo de arranque en frío al abrir desde el icono.

## 2.8.44
- Transición única y limpia al abrir FamiChat: se eliminó el doble destello del logo entre la pantalla de inicio de Android y los Chats.
- Restauración inmediata de sesión también en la primera apertura tras actualizar, sin mostrar una segunda pantalla de carga.

## 2.8.43
- Arranque en frío mucho más rápido: optimización del tamaño de la app (R8) para acelerar la apertura inicial desde el icono.
- Restauración inmediata de la sesión y el perfil guardado al abrir, entrando a Chats desde el primer cuadro sin esperar lecturas secundarias.
- Procesamiento de la lista de chats fuera del hilo principal y carga diferida de secciones secundarias para que el inicio se sienta instantáneo.

## 2.8.42
- Pantalla de inicio oficial de Android con el logo de FamiChat al abrir la app para evitar parpadeos o pantallas vacías en el arranque.
- Carga inmediata del tema y tamaño de letra guardados antes de dibujar el primer cuadro.
- Nueva línea de tiempo local del último arranque en Ajustes → Diagnóstico (solo administrador) para verificar los tiempos y eventos de inicio sin consultas adicionales.

## 2.8.41
- Rediseño completo de Ajustes → Actualizaciones con la tarjeta limpia de «Buscar actualizaciones» y «Novedades de esta versión», y «Detalles técnicos» con etiqueta Admin solo para el administrador.
- Nuevos cuadros emergentes limpios para «Estás al día», «Hay una versión nueva» con sección «Qué incluye», «Buscando…», «Descargando», «Lista para instalar», permiso de instalación y errores.
- Caché de 10 minutos al buscar actualizaciones manualmente para evitar consultas repetidas innecesarias y límite de espera de 10 segundos.

## 2.8.40
- Nueva opción "Compartir FamiChat" en Ajustes para enviar el archivo de la app con un nombre limpio (FamiChat-2.8.40.apk) sin texto técnico del paquete.

## 2.8.39
- Ajustes → Actualizaciones abre directamente la pantalla renovada con el estado de la versión, tarjeta "Qué incluye", historial bajo demanda, botón "Actualizar ahora" y opción "Más tarde" por 24 horas.
- "Novedades de esta versión" vuelve a estar disponible directamente en Ajustes.

## 2.8.38
- Pantalla Actualizaciones ajustada exactamente con la tarjeta limpia de dos opciones: "Buscar actualizaciones" y "Novedades de esta versión", sin textos adicionales afuera.
- Al tocar "Buscar actualizaciones" se abre la pantalla completa de verificación, novedades de la nueva versión y descarga.

## 2.8.37
- Se restauró la vista directa de Actualizaciones con la versión instalada, el estado y las opciones "Buscar actualizaciones" y "Novedades de esta versión" en una sola pantalla.

## 2.8.36
- Actualizaciones ahora abre un menú limpio con solo "Buscar actualizaciones" y "Novedades de esta versión", sin leyendas adicionales afuera.
- Al tocar "Buscar actualizaciones" se abre la pantalla dedicada con el estado de la versión, novedades de la nueva actualización y descarga.

## 2.8.35
- "Novedades de esta versión" ahora vive dentro de Actualizaciones junto a "Buscar actualizaciones" en una tarjeta agrupada limpia, dejando Ajustes más ordenado.

## 2.8.34
- Pantalla de Actualizaciones renovada con resumen claro en "Qué incluye" y enlace al historial de versiones bajo demanda.
- Nuevo botón de píldora "Actualizar ahora" y opción "Más tarde" que pospone el aviso por 24 horas manteniendo el indicador en Ajustes.
- Mejor presentación de los estados de búsqueda, descarga, instalación y errores en modo claro, oscuro y letra grande.

## 2.8.33
- Notificaciones instantáneas desde el servidor sin el aviso fijo "FamiChat activo" para ahorrar batería como en las apps de mensajería comerciales.
- Se evitaron avisos duplicados cuando ya tienes FamiChat abierto en pantalla.
- Nueva opción en Ajustes → Notificaciones por si algún teléfono sin servicios de Google necesita activar la conexión permanente.

## 2.8.32
- La barra de descarga de actualizaciones ahora llega suavemente al 100% y muestra "Descarga completa" antes de iniciar la instalación.

## 2.8.31
- Nuevo botón estilo píldora en Actualizaciones con azul vibrante, respuesta táctil suave y estado integrado "Buscando..." con indicador de carga.

## 2.8.30
- Novedades de esta versión ahora muestra los cambios reales de cada actualización al instante y sin internet.
- Barra de progreso en vivo al descargar nuevas versiones desde Actualizaciones.
- Tema oscuro completo en Mi perfil y avisos de confirmación inmediatos en la misma pantalla donde guardas tus cambios.
- Menú superior de tres puntos y pantalla de Ajustes renovados con apariencia adaptable y tamaño de letra.
