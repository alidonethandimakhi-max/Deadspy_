/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.content

import androidx.compose.runtime.Composable
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.ui.screens.content.navigateToDownload
import com.movtery.zalithlauncher.ui.screens.navigateTo
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel

@Composable
fun LauncherScreen(
    backStackViewModel: ScreenBackStackViewModel,
    navigateToVersions: (Version) -> Unit,
    onLaunchGame: (Version?) -> Unit,
    openFileManager: (String) -> Unit,
) {
    BaseScreen(
        screenKey = NormalNavKey.LauncherMain,
        currentKey = backStackViewModel.mainScreen.currentKey
    ) { _ ->
        val versionsManager: () -> Unit = {
            backStackViewModel.mainScreen.removeAndNavigateTo(
                remove = NestedNavKey.VersionSettings::class,
                screenKey = NormalNavKey.VersionsManager
            )
        }
        // Opens one page of the selected version, or the version list when there is none
        fun versionPage(page: NormalNavKey.Versions?) {
            val version = VersionsManager.currentVersion.value ?: return versionsManager()
            if (page == null) return navigateToVersions(version)
            val key = NestedNavKey.VersionSettings(version)
            key.backStack.navigateTo(page)
            backStackViewModel.mainScreen.navigateTo(screenKey = key, useClassEquality = true)
        }

        DeadspyHome(
            DeadspyNav(
                play = {
                    if (VersionsManager.currentVersion.value == null) versionsManager()
                    else onLaunchGame(null)
                },
                versions = versionsManager,
                versionSettings = { versionPage(null) },
                mods = { versionPage(NormalNavKey.Versions.ModsManager) },
                worlds = { versionPage(NormalNavKey.Versions.SavesManager) },
                settings = {
                    backStackViewModel.mainScreen.removeAndNavigateTo(
                        removes = backStackViewModel.clearBeforeNavKeys,
                        screenKey = backStackViewModel.settingsScreen
                    )
                },
                account = {
                    backStackViewModel.mainScreen.navigateTo(
                        screenKey = NestedNavKey.AccountManager(FirstLoginMenu.NONE),
                        useClassEquality = true
                    )
                },
                download = { backStackViewModel.navigateToDownload() },
                files = { openFileManager(PathManager.DIR_FILES_EXTERNAL.absolutePath) },
                multiplayer = {
                    backStackViewModel.mainScreen.removeAndNavigateTo(
                        removes = backStackViewModel.clearBeforeNavKeys,
                        screenKey = NormalNavKey.Multiplayer
                    )
                },
            )
        )
    }
}
