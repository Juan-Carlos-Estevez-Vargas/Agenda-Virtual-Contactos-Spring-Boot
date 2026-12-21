// Comportamiento común de AgendeX. Sin scripts en línea: la CSP solo permite
// archivos propios ('self').
document.addEventListener("DOMContentLoaded", function () {
  if (window.M) {
    M.Sidenav.init(document.querySelectorAll(".sidenav"));
    M.Modal.init(document.querySelectorAll(".modal"));
    M.CharacterCounter.init(document.querySelectorAll("[data-length]"));
    // Sube las etiquetas de los campos que ya traen valor (perfil, editar contacto).
    M.updateTextFields();
  }

  // Formularios con data-confirmar piden confirmación antes de enviarse.
  document.querySelectorAll("form[data-confirmar]").forEach(function (form) {
    form.addEventListener("submit", function (evento) {
      if (!window.confirm(form.getAttribute("data-confirmar"))) {
        evento.preventDefault();
      }
    });
  });

  // Los filtros del listado se aplican al cambiar, sin botón extra.
  document.querySelectorAll("[data-enviar-al-cambiar]").forEach(function (campo) {
    campo.addEventListener("change", function () {
      campo.form.submit();
    });
  });

  // Botones que muestran u ocultan un bloque (por ejemplo, renombrar un grupo).
  document.querySelectorAll("[data-alternar]").forEach(function (boton) {
    boton.addEventListener("click", function () {
      var objetivo = document.getElementById(boton.getAttribute("data-alternar"));
      if (objetivo) {
        objetivo.classList.toggle("oculto");
        var campo = objetivo.querySelector("input[type=text]");
        if (campo && !objetivo.classList.contains("oculto")) {
          campo.focus();
        }
      }
    });
  });

  // Cambiar entre modo claro y oscuro (tema.js ya aplicó el inicial).
  document.querySelectorAll("[data-cambiar-tema]").forEach(function (boton) {
    function pintar() {
      var oscuro = document.documentElement.getAttribute("data-tema") === "oscuro";
      var icono = boton.querySelector("i");
      if (icono) {
        icono.textContent = oscuro ? "light_mode" : "dark_mode";
      }
      boton.setAttribute("aria-pressed", oscuro ? "true" : "false");
    }
    pintar();
    boton.addEventListener("click", function () {
      var oscuro = document.documentElement.getAttribute("data-tema") !== "oscuro";
      document.documentElement.setAttribute("data-tema", oscuro ? "oscuro" : "claro");
      try {
        window.localStorage.setItem("agendex-tema", oscuro ? "oscuro" : "claro");
      } catch (e) {
        // Sin almacenamiento (modo privado): el cambio dura hasta recargar.
      }
      document.querySelectorAll("[data-cambiar-tema]").forEach(function (b) {
        var i = b.querySelector("i");
        if (i) {
          i.textContent = oscuro ? "light_mode" : "dark_mode";
        }
        b.setAttribute("aria-pressed", oscuro ? "true" : "false");
      });
    });
  });

  // Instalar como app (PWA): el service worker solo guarda archivos estáticos.
  if ("serviceWorker" in navigator) {
    navigator.serviceWorker.register("/sw.js").catch(function () {
      // Sin service worker la app funciona igual, solo no se instala.
    });
  }
});
