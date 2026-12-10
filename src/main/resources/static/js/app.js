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
});
