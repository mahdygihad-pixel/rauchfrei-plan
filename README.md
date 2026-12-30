# 25 Tage rauchfrei

Android-App für das 25-Tage-Einnahmeschema von Cytisin 1,5 mg (Asmoken). Sie klingelt bei jeder Tablette und danach alle 10 Minuten, bis abgehakt ist.

- Jede Person stellt beim ersten Öffnen ihren eigenen Starttag und ihre Uhrzeit ein.
- Die nächste Tablette wird erst nach dem vollen Abstand seit der letzten Einnahme fällig.
- Alles bleibt auf dem Handy. Die App hat keine Internet-Berechtigung.

Ab Android 8. Abstände und Höchstmengen stammen aus der [Gebrauchsinformation](https://asmoken.at/assets/downloads/asmoken_gebrauchsinformation.pdf), Stand Oktober 2025. Für die Tage 21 bis 25 nennt sie keinen Abstand; die App plant die optionale zweite Tablette 10 Stunden nach der ersten.

Privates Projekt, nicht vom Hersteller. Kein Ersatz für Packungsbeilage, Arzt oder Apotheke.

## Bauen

`bash bauen.sh` braucht nur ein Android-SDK (`ANDROID_HOME`) und Java. `test/handy.py` bedient die App auf einem virtuellen Handy.
