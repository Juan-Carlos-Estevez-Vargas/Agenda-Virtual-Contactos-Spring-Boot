// Tutorial guiado de AgendeX. Lee los pasos del bloque #tutorial de la página
// (cada <section> es un paso; data-objetivo es el elemento que se resalta) y
// los muestra uno a uno en un diálogo accesible: se maneja con el teclado,
// Esc lo cierra y el foco vuelve a donde estaba.
(function () {
  "use strict";

  function marcarVisto(contenedor) {
    var url = contenedor.getAttribute("data-url-visto");
    var token = document.querySelector("meta[name=_csrf]");
    var cabecera = document.querySelector("meta[name=_csrf_header]");
    if (!url || !token || !cabecera || !window.fetch) {
      return;
    }
    var opciones = { method: "POST", headers: {}, credentials: "same-origin" };
    opciones.headers[cabecera.getAttribute("content")] = token.getAttribute("content");
    window.fetch(url, opciones).catch(function () {
      // Si falla, se volverá a mostrar la próxima vez: no es grave.
    });
  }

  function visible(elemento) {
    return elemento && elemento.offsetParent !== null && elemento.getClientRects().length > 0;
  }

  function iniciar(contenedor) {
    var pasos = Array.prototype.slice.call(contenedor.querySelectorAll("section"));
    if (pasos.length === 0) {
      return;
    }
    var textos = {
      anterior: contenedor.getAttribute("data-anterior") || "Anterior",
      siguiente: contenedor.getAttribute("data-siguiente") || "Siguiente",
      terminar: contenedor.getAttribute("data-terminar") || "Terminar",
      saltar: contenedor.getAttribute("data-saltar") || "Saltar",
      de: contenedor.getAttribute("data-de") || "de"
    };
    var focoPrevio = document.activeElement;
    var actual = 0;
    var resaltado = null;

    var fondo = document.createElement("div");
    fondo.className = "tutorial-fondo";
    var dialogo = document.createElement("div");
    dialogo.className = "tutorial-dialogo";
    dialogo.setAttribute("role", "dialog");
    dialogo.setAttribute("aria-modal", "true");
    dialogo.setAttribute("aria-labelledby", "tutorial-titulo");
    dialogo.setAttribute("aria-describedby", "tutorial-texto");
    dialogo.tabIndex = -1;

    var titulo = document.createElement("h2");
    titulo.id = "tutorial-titulo";
    var texto = document.createElement("p");
    texto.id = "tutorial-texto";
    var pie = document.createElement("div");
    pie.className = "tutorial-pie";
    var progreso = document.createElement("span");
    progreso.className = "tutorial-progreso";
    var botones = document.createElement("div");
    var saltar = boton(textos.saltar, "btn-flat");
    var anterior = boton(textos.anterior, "btn-flat");
    var siguiente = boton(textos.siguiente, "btn indigo");
    botones.appendChild(saltar);
    botones.appendChild(anterior);
    botones.appendChild(siguiente);
    pie.appendChild(progreso);
    pie.appendChild(botones);
    dialogo.appendChild(titulo);
    dialogo.appendChild(texto);
    dialogo.appendChild(pie);

    function boton(etiqueta, clase) {
      var b = document.createElement("button");
      b.type = "button";
      b.className = clase;
      b.textContent = etiqueta;
      return b;
    }

    function quitarResaltado() {
      if (resaltado) {
        resaltado.classList.remove("tutorial-resaltado");
        resaltado = null;
      }
    }

    function mostrar(i) {
      actual = i;
      var paso = pasos[i];
      quitarResaltado();
      var selector = paso.getAttribute("data-objetivo");
      var objetivo = selector ? document.querySelector(selector) : null;
      if (visible(objetivo)) {
        resaltado = objetivo;
        objetivo.classList.add("tutorial-resaltado");
        objetivo.scrollIntoView({ block: "center", behavior: "smooth" });
        fondo.hidden = true;
      } else {
        fondo.hidden = false;
      }
      titulo.textContent = paso.getAttribute("data-titulo") || "";
      texto.textContent = paso.textContent.trim().replace(/\s+/g, " ");
      progreso.textContent = (i + 1) + " " + textos.de + " " + pasos.length;
      anterior.disabled = i === 0;
      siguiente.textContent = i === pasos.length - 1 ? textos.terminar : textos.siguiente;
      dialogo.focus();
    }

    function cerrar() {
      quitarResaltado();
      document.removeEventListener("keydown", teclado);
      fondo.remove();
      dialogo.remove();
      marcarVisto(contenedor);
      if (focoPrevio && focoPrevio.focus) {
        focoPrevio.focus();
      }
    }

    function teclado(evento) {
      if (evento.key === "Escape") {
        cerrar();
      } else if (evento.key === "Tab") {
        // Mantiene el foco dentro del diálogo.
        var enfocables = Array.prototype.filter.call(dialogo.querySelectorAll("button"), function (b) {
          return !b.disabled;
        });
        var primero = enfocables[0];
        var ultimo = enfocables[enfocables.length - 1];
        if (evento.shiftKey && (document.activeElement === primero || document.activeElement === dialogo)) {
          evento.preventDefault();
          ultimo.focus();
        } else if (!evento.shiftKey && document.activeElement === ultimo) {
          evento.preventDefault();
          primero.focus();
        }
      }
    }

    saltar.addEventListener("click", cerrar);
    anterior.addEventListener("click", function () {
      if (actual > 0) {
        mostrar(actual - 1);
      }
    });
    siguiente.addEventListener("click", function () {
      if (actual < pasos.length - 1) {
        mostrar(actual + 1);
      } else {
        cerrar();
      }
    });
    fondo.addEventListener("click", cerrar);
    document.addEventListener("keydown", teclado);
    document.body.appendChild(fondo);
    document.body.appendChild(dialogo);
    mostrar(0);
  }

  document.addEventListener("DOMContentLoaded", function () {
    var contenedor = document.getElementById("tutorial");
    if (!contenedor) {
      return;
    }
    if (contenedor.getAttribute("data-auto") === "true") {
      iniciar(contenedor);
    }
    document.querySelectorAll("[data-iniciar-tutorial]").forEach(function (b) {
      b.addEventListener("click", function () {
        iniciar(contenedor);
      });
    });
  });
})();
