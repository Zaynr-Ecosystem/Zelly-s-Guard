// Copyright (c) 2026 Zar
//
// This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
//
// Zelly's Guard is free software: you can redistribute it and/or modify it
// under the terms of the GNU General Public License as published by
// the Free Software Foundation, either version 3 of the License, or
// (at your option) any later version. It is distributed WITHOUT ANY
// WARRANTY. See the LICENSE file at the root of this repository.

dependencies {
    compileOnly("org.yaml:snakeyaml:2.4")
    testImplementation("org.yaml:snakeyaml:2.4")
    testImplementation("org.xerial:sqlite-jdbc:${project.property("sqliteVersion")}")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
