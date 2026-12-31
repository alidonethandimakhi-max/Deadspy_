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

package com.movtery.petlib

/** 循环动画预设 */
enum class PetAnimation(internal val id: Int) {
    /** 待机动画 */
    Idle(0),
    /** 行走动画 */
    Walking(1),
    /** Deadspy emotes */
    Wave(2),
    Dance(3),
    Cheer(4),
    Jump(5),
    Bow(6),
    Nod(7),
    SixSeven(8),
    Sit(9),
    PowerUp(10),
    Void(11),
    Galaxy(12),
    Spin(13),
    Dab(14),
    Floss(15),
    Clap(16),
    Carry(17),
    Run(18),
    Fall(19),
    Land(20),
    Throne(21),
}