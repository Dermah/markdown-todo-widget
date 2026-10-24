package de.yukigasai.obsidiantodowidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FindVaultNameTest {
    private val vault = "/Obsidian/obsidian-vaults/Obsidian Vault/.obsidian"

    @Test
    fun findsVaultAboveThePickedFolder() {
        assertEquals("Obsidian Vault", findVaultName("/Obsidian/obsidian-vaults/Obsidian Vault/Todo/") { it == vault })
    }

    @Test
    fun findsVaultWhenThePickedFolderIsTheVault() {
        assertEquals("Obsidian Vault", findVaultName("/Obsidian/obsidian-vaults/Obsidian Vault/") { it == vault })
    }

    @Test
    fun returnsNullOutsideAVault() {
        assertNull(findVaultName("/Documents/Notes/") { it == vault })
    }
}
