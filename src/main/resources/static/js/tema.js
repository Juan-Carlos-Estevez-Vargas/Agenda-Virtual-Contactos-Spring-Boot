// Se carga en el <head> (sin defer) para aplicar el tema antes de pintar la
// página y evitar un destello claro. La elección se guarda en el navegador;
// sin elección, se sigue el modo del sistema.
(function () {
  var guardado = null;
  try {
    guardado = window.localStorage.getItem("agendex-tema");
  } catch (e) {
    guardado = null;
  }
  var oscuro = guardado ? guardado === "oscuro"
    : window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
  document.documentElement.setAttribute("data-tema", oscuro ? "oscuro" : "claro");
})();
