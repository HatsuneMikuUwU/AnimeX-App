package com.uwu.animex.ui.navigation

import top.yukonga.miuix.kmp.nav.core.NavBackStack

class Navigator(private val stack: NavBackStack) {
    fun push(route: Route) {
        stack.add(route)
    }

    fun openDetail(id: String) {
        val originUid = (stack.lastOrNull() as? Route)?.uid.orEmpty()
        val resolved =
            if (originUid.isNotBlank()) {
                DetailTransitionRegistry.resolve(originUid, id)
            } else {
                Route.Detail(id)
            }
        val target = if (stack.any { (it as? Route)?.uid == resolved.uid }) Route.Detail(id) else resolved
        push(target)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun replaceTop(route: Route) {
        stack[stack.lastIndex] = route
    }

    /** Closes the login page and everything above it. */
    fun closeLogin() {
        val index = stack.indexOfLast { it is Route.Login }
        if (index > 0) {
            while (stack.size > index) stack.removeAt(stack.lastIndex)
        }
    }
}
