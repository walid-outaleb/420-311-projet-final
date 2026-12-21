package com.transit.engine;

/**
 * Un événement survenu pendant la simulation (montée, correspondance, arrivée).
 * Immuable : peut être publié depuis les threads de travail et lu par l'interface sans verrou.
 *
 * @param tick tick simulé au moment de l'événement
 * @param text description courte destinée au tableau de bord
 */
public record Event(long tick, String text) {
}
