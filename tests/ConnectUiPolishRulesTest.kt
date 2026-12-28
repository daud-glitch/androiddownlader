package com.ddownloader.app

import org.junit.Assert.*
import org.junit.Test

class ConnectUiPolishRulesTest {
    @Test fun compactDrawerDoesNotCoverTheScreen(){
        assertEquals(240,ConnectUiPolishRules.drawerWidth(320))
        assertEquals(270,ConnectUiPolishRules.drawerWidth(360))
        assertEquals(280,ConnectUiPolishRules.drawerWidth(412))
    }
    @Test fun narrowWindowsAndTabletsRemainBounded(){
        for(width in listOf(160,240,320,600,840,1200)){
            val drawer=ConnectUiPolishRules.drawerWidth(width)
            assertTrue(drawer<width)
            assertTrue(drawer<=280)
        }
    }
}
