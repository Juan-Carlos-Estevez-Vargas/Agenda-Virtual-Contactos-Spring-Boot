// Traduce la página "sin conexión" al idioma del navegador. Sin conexión no
// hay servidor que la traduzca, así que los textos van aquí.
(function () {
  "use strict";
  var textos = {
    en: ["Offline", "There is no internet right now. Your contacts are not stored on the device (for privacy), so you need a connection to see them.", "Try again"],
    pt: ["Sem conexão", "Não há internet neste momento. Seus contatos não ficam guardados no dispositivo (por privacidade), então você precisa de conexão para vê-los.", "Tentar de novo"],
    fr: ["Hors connexion", "Pas d'internet pour le moment. Vos contacts ne sont pas enregistrés sur l'appareil (par confidentialité) : il faut une connexion pour les voir.", "Réessayer"]
  };
  var idiomas = navigator.languages || [navigator.language || "es"];
  for (var i = 0; i < idiomas.length; i++) {
    var codigo = String(idiomas[i]).slice(0, 2).toLowerCase();
    if (codigo === "es") {
      return;
    }
    var t = textos[codigo];
    if (t) {
      document.documentElement.lang = codigo;
      document.title = t[0] + " | AgendeX";
      document.getElementById("offline-titulo").textContent = t[0];
      document.getElementById("offline-texto").textContent = t[1];
      document.getElementById("offline-reintentar").textContent = t[2];
      return;
    }
  }
})();
