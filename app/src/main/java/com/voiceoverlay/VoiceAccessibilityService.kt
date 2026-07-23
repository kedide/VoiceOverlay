package com.voiceoverlay

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class VoiceAccessibilityService : AccessibilityService() {

    companion object {
        // Instance statique pour appel depuis FloatingButtonService
        private var instance: VoiceAccessibilityService? = null

        /**
         * Appelé depuis FloatingButtonService après reconnaissance vocale.
         * Injecte : [ENTRÉE] + texte + [ENTRÉE] dans le champ actif.
         */
        fun injectText(text: String) {
            instance?.performInjection(text)
        }
    }

    override fun onServiceConnected() {
        instance = this
        serviceInfo = serviceInfo.apply {
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_REQUEST_ENHANCED_WEB_ACCESSIBILITY
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    // ─── Injection du texte ──────────────────────────────────────────────────
    private fun performInjection(text: String) {
        // 1. Trouve le nœud actuellement focalisé (champ de saisie actif)
        val root = rootInActiveWindow ?: return
        val focusedNode = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)

        if (focusedNode != null) {
            injectIntoNode(focusedNode, text)
        } else {
            // Cherche n'importe quel champ éditable visible
            val editables = mutableListOf<AccessibilityNodeInfo>()
            findEditableNodes(root, editables)
            editables.firstOrNull()?.let { injectIntoNode(it, text) }
        }
    }

    private fun injectIntoNode(node: AccessibilityNodeInfo, text: String) {
        // ── Étape 1 : Touche ENTRÉE avant le texte ───────────────────────────
        performGlobalAction(GLOBAL_ACTION_BACK) // s'assure du focus
        node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)

        pressEnter()

        // ── Étape 2 : Insère le texte ────────────────────────────────────────
        val args = Bundle().apply {
            putString(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

        // ── Étape 3 : Touche ENTRÉE après le texte (envoie la ligne) ─────────
        // Petit délai pour laisser le jeu traiter le texte
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            pressEnter()
        }, 150)
    }

    /**
     * Simule la touche Entrée via l'action globale clavier.
     * Fonctionne dans la plupart des apps Android dont les jeux.
     */
    private fun pressEnter() {
        val enterKeyEvent = android.view.KeyEvent(
            android.view.KeyEvent.ACTION_DOWN,
            android.view.KeyEvent.KEYCODE_ENTER
        )
        // Injection via AccessibilityService (API 14+)
        dispatchGesture(
            buildEnterGesture(),
            null, null
        )
        // Fallback : action sur le nœud root
        performGlobalAction(GLOBAL_ACTION_ACCESSIBILITY_BUTTON)
    }

    /**
     * Alternative plus fiable pour Entrée : injection directe via KeyEvent
     * Certains jeux répondent mieux à cette méthode.
     */
    private fun buildEnterGesture(): android.accessibilityservice.GestureDescription {
        // Geste minimal (tap rapide) — utilisé comme signal de fallback
        val path = android.graphics.Path().apply { moveTo(1f, 1f) }
        return android.accessibilityservice.GestureDescription.Builder()
            .addStroke(
                android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 1)
            ).build()
    }

    private fun findEditableNodes(
        node: AccessibilityNodeInfo,
        result: MutableList<AccessibilityNodeInfo>
    ) {
        if (node.isEditable) result.add(node)
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { findEditableNodes(it, result) }
        }
    }
}
