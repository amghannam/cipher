# Third-Party Notices

CIPHER includes the following third-party components. Each one remains under its own license.

| Component               | License                                                                               | Project                                     |
|:------------------------|:--------------------------------------------------------------------------------------|:--------------------------------------------|
| OpenJDK runtime         | GPL-2.0 with Classpath Exception, or the license of the JDK vendor used for the build | https://openjdk.org                         |
| OpenJFX                 | GPL-2.0 with Classpath Exception                                                      | https://openjfx.io                          |
| Google Tink             | Apache-2.0                                                                            | https://github.com/tink-crypto/tink-java    |
| Google Gson             | Apache-2.0                                                                            | https://github.com/google/gson              |
| Protocol Buffers        | BSD-3-Clause                                                                          | https://protobuf.dev                        |
| Error Prone annotations | Apache-2.0                                                                            | https://errorprone.info                     |
| JSR 305 annotations     | Apache-2.0                                                                            | https://github.com/findbugsproject/findbugs |
| SLF4J                   | MIT                                                                                   | https://www.slf4j.org                       |
| Logback                 | EPL-2.0 or LGPL-2.1                                                                   | https://logback.qos.ch                      |
| IBM Plex                | SIL Open Font License 1.1                                                             | https://github.com/IBM/plex                 |
| Chakra Petch            | SIL Open Font License 1.1                                                             | https://github.com/m4rc1e/Chakra-Petch      |
| EFF large word list     | CC BY 4.0, https://creativecommons.org/licenses/by/4.0/                               | https://www.eff.org/dice                    |

The font licenses are included in the application archive under `fonts/`. The word list was created by the Electronic
Frontier Foundation. CIPHER includes its words without the dice numbers.

The script `tools/decrypt_cph.py` requires the Python package [cryptography](https://github.com/pyca/cryptography),
which is licensed under Apache-2.0 or BSD-3-Clause. It is not included and has to be installed separately.
