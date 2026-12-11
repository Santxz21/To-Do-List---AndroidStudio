## To Do List



Descripcion breve:

To Do List es una aplicacion movil para Android, hecha en Kotlin, para organizar tareas del dia a dia. Cada usuario tiene su propia cuenta y puede crear tareas con fecha, hora, prioridad y categoria, verlas en una lista, buscarlas y filtrarlas, o consultarlas en un calendario. Tambien tiene perfil, configuracion (tema, idioma y notificaciones) y un sensor de movimiento: al agitar el celular pregunta si se quiere cerrar sesion (en Perfil) o completar una tarea (en las demas pantallas).

El registro de usuarios usa un servicio HTTP, y los usuarios y tareas se guardan en una base de datos SQLite en el celular.



## Requisitos:

Celular o emulador con Android 15 (API 35) o superior.

Para registrar usuarios nuevos: el servidor de la API encendido y el celular en la misma red que el servidor.

Permiso de notificaciones, la app lo pide al abrirse o al activar las notificaciones en Configuracion.

Para correr el proyecto desde el codigo fuente se necesita Android Studio con el SDK 37 instalado.



## Pasos de instalacion / ejecucion:

La instalacion se hace con el APK que viene en el proyecto:

&#x20;   APK/app-debug.apk



En un celular Android:

Copiar el archivo app-debug.apk al celular (por USB, Drive, WhatsApp, etc.).

Abrirlo desde el administrador de archivos.

Si el celular lo pide, activar "Instalar apps de origen desconocido" o "Permitir desde esta fuente".

Pulsar Instalar y esperar a que termine.

Abrir To Do List desde el menu de apps.

Cuando pregunte por el permiso de notificaciones, pulsar Permitir.



Usuario de prueba (ya trae tareas de ejemplo y funciona sin internet):

&#x20;   Usuario:    Admin123

&#x20;   Contrasena: pepe



Tambien se puede crear una cuenta desde "No tienes cuenta? Registrate". Despues del registro, el inicio de sesion se hace con el correo que se uso.



## Modelo de datos:



user\_id             INT PRIMARY KEY AUTOINCREMENT,

username       STRING NOT NULL UNIQUE,

name           STRING NOT NULL,

email          STRING NOT NULL,

salt           STRING NOT NULL,

password\_hash  STRING NOT NULL





tareas\_id    	INT PRIMARY KEY AUTOINCREMENT,

user\_id      	INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,

title        	STRING NOT NULL,

description  	STRING NOT NULL DEFAULT,

date         	STRING NOT NULL,

time         	STRING NOT NULL,

priority     	STRING NOT NULL,

category     	STRING NOT NULL,

done         	INT NOT NULL DEFAULT



## Preferencias guardadas:



Con DataStore Preferences se guarda lo siguiente, y sigue ahi aunque se cierre la aplicacion:



La sesion iniciada (usuario, nombre y correo), para que al abrir la app otra vez no pida iniciar sesion.

El tema (oscuro o claro).

El idioma (espanol o ingles).

Si las notificaciones estan activadas o no.



Al cerrar sesion se borra solo la sesion y el tema, idioma y notificaciones se conservan. El boton "Restablecer configuracion" regresa el tema, idioma y notificaciones a sus valores por defecto (tema oscuro, espanol y notificaciones activadas)



## Servicio HTTP / API utilizado:



La app usa Retrofit con Gson para registrar usuarios en un servidor.

&#x20;   URL base:  http://192.168.1.101:3000/

&#x20;   Endpoint:  POST /users



Estructura del JSON:

&#x20;   {

&#x20;     "name": "Nombre completo",

&#x20;     "email": "correo@ejemplo.com",

&#x20;     "password": "contrasena",

&#x20;     "photoUrl": "http://localhost"

&#x20;   }



La respuesta puede traer un campo "mensaje" o "message", que se muestra en pantalla.

Flujo del registro: primero se manda la peticion al servidor, y si responde con exito el usuario tambien se guarda en la base local para poder iniciar sesion y guardar sus tareas.



Manejo de errores:

Si el servidor responde con error, por ejemplo 400 o 500, la app muestrara "Error del servidor" con el codigo.

Si no hay conexion o el servidor esta apagado, la app muestrara "Error de conexion" con el detalle.





## Configuracion necesaria:



Servidor: debe estar encendido en el puerto 3000 y el celular en la misma red que la computadora donde corre.

IP del servidor: Si cambia la IP, hay que modificarla ahi y volver a generar el APK.

Permisos: (AndroidManifest.xml): INTERNET y POST\_NOTIFICATIONS.

Para probar el sensor en el emulador: Extended controls, Virtual sensors, Move. En un celular fisico solo hay que agitarlo.

