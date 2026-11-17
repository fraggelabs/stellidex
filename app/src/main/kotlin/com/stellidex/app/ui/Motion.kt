package com.stellidex.app.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/*
 * Appens vanligaste övergångar, alla med fjädrarna i Materials rörelseschema
 * (MaterialTheme.motionScheme, MotionScheme.expressive()):
 *  - effects (utan svikt) för opacitet och färg;
 *  - spatial (med Expressive-svikten) för läge, storlek och skala.
 */

/** Tona in. */
@Composable
fun fadeInEffect(): EnterTransition = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec())

/** Tona ut, lite snabbare än in. */
@Composable
fun fadeOutEffect(): ExitTransition = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())

/** En knapp eller ett chip som dyker fram: tonas in och växer från [initialScale]. */
@Composable
fun popIn(initialScale: Float): EnterTransition =
    fadeInEffect() + scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale)

/** En knapp eller ett chip som går undan: tonas ut och krymper till [targetScale]. */
@Composable
fun popOut(targetScale: Float): ExitTransition =
    fadeOutEffect() + scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale)

/** Något som fälls ut på höjden (en licenstext, ett mål med detaljer). */
@Composable
fun expandIn(): EnterTransition =
    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeInEffect()

/** Något som fälls ihop på höjden. */
@Composable
fun shrinkOut(): ExitTransition =
    shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOutEffect()
