# Changelog

Alle nennenswerten Änderungen an Starfare. Format nach
[Keep a Changelog](https://keepachangelog.com/de/1.1.0/), Versionierung nach
[SemVer](https://semver.org/lang/de/). Beim Release wird der Abschnitt
`## Unreleased` in `## <appVersion> - <Datum>` umbenannt; der Release-Job
verwendet diesen Abschnitt als Release-Notes und bricht ohne ihn ab.

## 0.7.4 - 2026-12-17

- **Ausgeschiedene verlassen die Partie als ausgeschieden:** Verlässt ein bereits untergegangenes Reich (ohne
  Systeme und ohne Flotten) eine laufende Partie, zählt es in der Plattform-Statistik und im Ergebnis als
  ausgeschieden statt als aufgegeben, und „Aufgeben“ wird im Kartenmenü ausgeblendet. Wer die Partie verlässt,
  solange er noch Systeme oder Flotten hält, zählt weiter als aufgegeben.
- **Plattform-Bibliotheken:** Vaadin auf `25.3.10` und `browserless-test` auf `25.3.3` aktualisiert.

## 0.7.3 - 2026-12-10

- **Gemeinsamer Angriff nur mit Direktflügen:** In erweiterten Partien bieten sich als Quellen nur noch Systeme an,
  die das Ziel ohne Zwischenhalt erreichen, und wie bisher Systeme ohne Sternstraße über Deep Space. Ein System, das
  nur über eine Station hinkommt, bekommt kein Rundenabzeichen mehr. Bisher bestimmte so ein Umweg die gemeinsame
  Ankunft: Alle anderen Quellen warteten Runden lang, die Flotte des Umwegs stand eine Runde an der Station und
  kämpfte dort mit. Verlege die Schiffe besser erst an ein näheres System. Bereits geplante Angriffe laufen wie
  geplant weiter.
- **Geplante Starts auf der Karte:** Die später startenden Teile eines gemeinsamen Angriffs stehen jetzt auf der
  Karte, als blasse gestrichelte Linie von der Quelle zum Ziel mit einem Abzeichen für Schiffe und Startrunde
  („25 · ab R32“). Bisher sah man nur reservierte Schiffe in der Garnison und den Eintrag im Reiter Flotten; der
  Angriff war auf der Karte erst zu erkennen, wenn alle Teile flogen.
- **Schnellere Wahl der Quelle:** Wählt man ein System als Quelle (Rechtsklick, „Flotte senden“, „Verlegung
  anlegen“) oder bricht die Wahl ab, werden nur noch Reichweite, Zielmarken und die Aktionen in den Details
  ausgetauscht. Bisher wurden die ganze Karte und die Detailseite neu aufgebaut. Auf einer großen Karte sinkt die
  Antwort damit von 85–93 KB auf 15–18 KB, und statt 144 Elementen entstehen nur noch 5 neu.

## 0.7.2 - 2026-12-07

- **Weniger Anfragen je Klick:** Ein Klick auf ein System, ein Reiterwechsel, ein Rechtsklick, das Öffnen des
  Sendedialogs und das Abgeben der Runde schicken nur noch eine Anfrage an den Server statt zwei oder drei.
  Aufklappbare Bereiche, Reiter, Checkboxen und Auswahllisten meldeten nach jedem Neuaufbau ihren Anfangszustand
  zurück, ohne dass du etwas getan hattest. Der Filterbereich im Bericht bleibt jetzt offen, während du mehrere
  Filter umschaltest.
- **Meldungen auf der Karte:** Bestätigungen und Ablehnungen auf der Karte, etwa „Flottenauftrag vorgemerkt.“,
  erscheinen als Zeile am unteren Rand, die nach fünf Sekunden von selbst verschwindet. Das Ausblenden braucht
  keine Anfrage mehr an den Server; bisher kostete jede Meldung drei.

## 0.7.1 - 2026-12-07

Was du gesehen hast, bleibt auf der Karte, und die getroffenen Imperien stehen in der Kopfzeile.

- **Letzte Sichtung bleibt:** Fällt ein fremdes System aus der Sicht deiner Sensoren, etwa weil die Flotte, die es
  sah, angekommen ist, bleibt es auf der Karte mit Besitzerfarbe, geschätzter Garnison und Produktion (`~`) und der
  Runde der Sichtung im Hinweistext. Bisher blieb nur, was ein Kampf gezählt hatte; ein Imperium, das du gerade
  getroffen hattest, verschwand sonst in der nächsten Runde wieder von der Karte. Eine Zählung aus einem Kampf geht
  einer gleich alten Sichtung vor. Die Computer planen weiter nur mit dem, was sie gerade sehen.
- **Getroffene Imperien in der Kopfzeile:** Neben Systemen, Produktion und Schiffen steht ein Punkt je getroffenem
  Imperium in seiner Farbe. Der Hinweistext nennt je Imperium, ob ihr verbündet seid, wie viele seiner Systeme du
  kennst, wie viele davon in Sicht sind oder wo und wann du es zuletzt gesehen hast; ein Klick öffnet die Bündnisse.

## 0.7.0 - 2026-12-05

Deep Space für alle: Auch die Computer fliegen durch Deep Space und überfallen das Hinterland.

- **Überfälle im Hinterland (Erweitert):** Computer suchen ab Runde 10 ein schwach besetztes System hinter der Front,
  über Sternenstraßen oder durch Deep Space, und schicken genug Schiffe für die Garnison bei Ankunft. Sie planen dabei
  nur mit dem, was sie sehen, und nehmen nur einen Teil ihrer freien Schiffe. Einfache Computer überfallen nie,
  normale selten (höchstens jede sechste Runde, einer zugleich), anspruchsvolle regelmäßig (jede dritte Runde, zwei
  zugleich). Wer sein Hinterland für die Front leert, muss damit rechnen.
- **Computer nutzen Deep Space (Erweitert):** Ein Computer, zu dessen Gegnern keine Sternenstraße führt, greift durch
  Deep Space an, und angedockte Flotten kehren ohne Straße durch Deep Space heim. Beides gilt auch in laufenden
  Partien. Die Computerstärken sind mit der neuen Reichweite nachgemessen und bleiben, wie sie sind.
- **Karte antwortet schneller:** Ein Klick auf ein fremdes System zeichnet nur noch die Ankunftsabzeichen des
  gemeinsamen Angriffs neu, nicht mehr die ganze Karte. Auf einer großen Karte in Erweitert schickt der Server je Klick
  18 statt 82 KB, in Klassisch 20 statt 45 KB.
- **Angedockte Flotten mit Anker:** Eine Flotte, die bei einem Partner angedockt ist oder an einer Station auftankt,
  zeigt auf der Karte einen Anker und einen gestrichelten Rand, statt scheinbar ohne Linie neben dem System zu schweben.
- **Neue Partie schneller:** Der Assistent legt die Partie an, setzt den Gastgeber auf seinen Platz, öffnet sie bei
  Bedarf für alle und startet eine Partie gegen den Computer in einem Schritt. Der Spielstand wird dabei einmal statt
  dreimal gespeichert.
- **Ausgeschiedene raus aus den Bündnissen:** Ein untergegangenes Reich tritt sofort aus seinem Bündnis aus, ein Bündnis
  mit nur noch einem Mitglied löst sich auf, und die übrigen Mitglieder lesen es im Bericht. Der Bündnisdialog bietet
  ausgeschiedene Reiche nicht mehr als Partner an, offene Abstimmungen mit ihnen verfallen.
- **Supernova in Erweitert entschärft:** Die Warnung kommt drei Runden vor der Explosion, eine Sonne, deren Verlust die
  Sternenstraßen eines Reichs und seiner Verbündeten zerreißen würde, bleibt stabil, und das führende Reich wird
  häufiger getroffen als die anderen.
- **Deep Space für Verlegung und gemeinsamen Angriff:** Verlegungen haben jetzt den Haken Deep Space (vorgewählt, wenn
  keine Sternenstraße hinführt). Beim gemeinsamen Angriff fliegt ein System ohne Straße zum Ziel durch Deep Space mit;
  Karte und Angriffsplan zeigen das an.
- **Mehr Reichweite in Erweitert:** Neue Partien haben 15 % mehr Reichweite je Reiseabschnitt, also mehr
  Querverbindungen. Laufende Partien behalten ihre Reichweite.
- **Weniger Schreiben:** Eine Aktion, die nichts ändert (etwa ein abgelehnter Befehl), speichert die Partie nicht mehr.
- **Wartung:** Gradle 9.9.3, Befunde der statischen Analyse aus 0.6.0 behoben.

## 0.6.0 - 2026-12-04

Rückmeldungen aus der Testpartie mit 0.5.3 und Ereignisse für die erweiterten Regeln.

- **Ereignisse in Erweitert:** Erweiterte Partien haben jetzt Galaxie-Ereignisse (Regelfassung 2.1.0). Die
  klassischen gibt es angepasst: Flugereignisse treffen nur Flotten im Flug, Aufschwung gibt einen Punkt Kapazität,
  Überläufer kommen nur zu Reichen ohne Bündnispartner. Neu sind Industrieunfall (Fortschritt der laufenden
  Ausbaustufe verloren), Technologieschub (Ausbaustufe sofort fertig), Stationsausfall (ein System dient zwei bis
  drei Runden nicht als Zwischenstation) und Wurmloch (eine Flotte überspringt ihre Stationen). Wie oft Ereignisse
  eintreten, bleibt wie in Klassisch; unter „Details“ lässt sich jedes einzeln abwählen. Erweiterte Partien, die
  vorher begonnen haben, laufen ohne Ereignisse zu Ende.
- **Ausscheiden gemeldet:** Wer sein letztes System verliert, aber noch Flotten unterwegs hat, bekommt eine
  Warnung. Ein Reich ohne Systeme und Flotten erfährt, dass es untergegangen ist; alle Reiche, die es getroffen
  haben, lesen „X ist ausgeschieden“. Ausgeschiedene schauen weiter zu und halten keine Runde mehr auf.
- **Erklärtexte nur im Tutorial:** Im normalen Spiel stehen Erklärungen nur noch als Tooltip; im Tutorial
  erscheinen sie als Hinweise, die sich abhaken lassen. Das gilt auch für den Assistenten „Neue Partie“.
- **Schieberegler:** „Ausbau im Reich“ und die Schiffszahlen je Quelle im Angriffsplan lassen sich mit einem
  Schieberegler setzen; +/- bleibt zum Feinjustieren.
- **Deep Space eingeklappt:** Führt eine Sternenstraße zum Ziel, steht Deep Space im eingeklappten Bereich
  „Reisedetails“ des Sende- und des Weiterflugdialogs.
- **Garnison nach Kampf exakt:** Nach einem Kampf zeigen Karte, Seitenleiste und Angriffsplan die gezählte
  Garnison mit Rundenstand („3 · Stand Runde 7“) statt einer Schätzung. Bei neutralen Systemen bleibt die Zahl
  gültig, solange die Sensoren dieselbe Größe sehen; die Produktion bleibt geschätzt.

## 0.5.3 - 2026-12-03

Rückmeldungen und Messung aus der Testpartie mit 0.5.2 (erweiterte Regeln).

- **Ausbauziel erklärt (Erweitert):** Unter „Ausbau bis Kapazität“ steht, ab welchem Wert ein Ziel möglich ist
  und woraus die Kapazität besteht, etwa „Ziel ab 12, denn die Kapazität ist 11. Auf der Karte steht sie als
  8 ↑3“. Die Zahl am Zahnrad der Karte sind die Schiffe je Runde, nicht die Kapazität; daher wirkte das kleinste
  Ziel wie „mindestens +4“. Die Kartenhilfe erklärt Zahnrad und ↑ entsprechend.
- **Deep Space farbig (Erweitert):** Flüge durch Deep Space sind pink: die Vorschau im Sendedialog, sobald der
  Haken gesetzt ist, die vorgemerkte Sendung (jetzt als gerade Linie statt über die Sternenstraßen, auch ohne
  erreichbare Straße) und die Flotte unterwegs mit Linie und Ring am Abzeichen. Auch der Weiterflug einer
  angedockten Flotte durch Deep Space ist so markiert.
- **Spielstand ohne Wiederholungsbilder:** Die Bilder der Zeitleiste liegen je Runde in der neuen Tabelle
  `game_replay_frames` (Migration V2_18) statt im Spielstand. Ein Speichern schreibt nur neue Bilder statt aller
  Runden; bisher machten sie 95 % des Spielstands aus. Laufende Partien ziehen beim nächsten Speichern um.
- **Schlachtbestätigungen einmal je Anfrage und Spieler:** Mehrere Kartenansichten desselben Spielers in einer
  Anfrage lesen die Bestätigungen nur noch einmal.

## 0.5.2 - 2026-12-02

Rückmeldungen aus der Testpartie mit 0.5.1 (erweiterte Regeln).

- **Kürzere Flugreichweite (Erweitert):** Die Reichweite je Abschnitt ist jetzt die längste Kante des kürzesten
  Netzes ohne Aufschlag (bisher mal 1,5). Gilt für neue Partien; laufende behalten ihre Reichweite.
- **Symbole auf der Karte:** Garnison und Produktion stehen unter dem Systemnamen mit Schild und Zahnrad statt
  „G:“ und „P:“, wie in der Seitenleiste; der Ausbaupfeil ↑ bleibt. Kartenhilfe und Vorlesetext ziehen mit.
- **Bündnisauswertung:** Nach einem Bündnissieg zeigt das Ergebnis je Mitglied Systeme, Anteil und
  Schiffssummen, die Summe gegen die Siegschwelle und die Runde der Gründung. In der Nachbetrachtung öffnet
  „Auswertung“ das Ergebnis erneut.
- **Angedockte Flotten weiterschicken (Erweitert):** Eine Flotte an einem verbündeten System meldet sich im
  Bericht („angedockt bei …“) und lässt sich mit „Senden“ an jedes Ziel schicken, immer als Ganzes, oder mit
  „Heimkehren“ zum nächsten eigenen System. Computer holen ihre angedockten Flotten heim. Die Seitenleiste zeigt
  verbündete Systeme als „Verbündetes System“ statt als Aufklärung.
- **Verbündete teilen die Sicht (Erweitert):** Systeme der Verbündeten zeigen Garnison und Produktion genau, und
  ihre Systeme und Flottenziele erweitern die eigene Aufklärung. Ihre Flotten und Befehle bleiben verborgen.
- **Bündnismeldungen (Erweitert):** Gründung, Beitritt, abgelehnte oder zurückgezogene Anfrage, Kündigung,
  Austritt und Auflösung stehen im nächsten Rundenbericht aller Beteiligten und als Schritt im Rundendurchgang,
  auch wenn ein Computer zugestimmt oder abgelehnt hat.
- **Reiche treffen:** Liegt ein System eines anderen Reichs am Rundenende in deiner Aufklärung oder erreicht
  seine Flotte eines deiner Systeme, habt ihr euch getroffen. Der Rundenbericht meldet das einmal für beide Seiten,
  in beiden Regeln. In den erweiterten Regeln sind Bündnisse nur mit getroffenen Reichen möglich; Computer lehnen
  Anfragen von Reichen ab, die sie nicht getroffen haben.
- **Bündnissieg erst bei 80 % (Erweitert):** Ein Bündnis braucht in neuen Partien gemeinsam 80 % aller Systeme,
  ein einzelnes Reich weiter 70 %.
- **Bündnisknopf auffälliger:** Der Knopf über den Reitern heißt jetzt „Bündnisse“ und zeigt die Zahl der
  Anfragen, die auf deine Antwort warten.
- **Reichsvorgabe abgesetzt (Erweitert):** „Ausbau im Reich“ steht im Industriefeld getrennt vom System und sagt,
  dass er für alle Systeme mit „Wie Reich“ gilt. Das Feld „Ausbau bis Kapazität“ ist breit genug für zweistellige
  Ziele.

## 0.5.1 - 2026-12-01

Rückmeldungen aus einer Testpartie mit den erweiterten Regeln.

- **Deep Space (Erweitert):** Eine einzelne Flotte kann direkt zu jedem Ziel fliegen, ohne Reichweitengrenze und
  ohne Stationen, braucht dafür aber die doppelte Reisezeit der Luftlinie. Der Versanddialog zeigt die Ankunft über
  die Sternenstraßen und über Deep Space nebeneinander und wählt Deep Space vor, wenn keine Sternenstraße das Ziel
  erreicht. Verlegungen fliegen weiter über die Sternenstraßen; Computergegner nutzen Deep Space noch nicht. Die
  Werte sind Startwerte zum Ausprobieren.
- **Größere Reichweite (Erweitert):** Die Reichweite je Abschnitt ist 1,5-mal so groß wie bisher, damit Systeme
  mehr als einen Weg nach draußen haben und keine langen Stränge entstehen. Gilt für neue Partien; laufende
  behalten ihre Reichweite.
- **Ausbau als Anteil (Erweitert):** Der Ausbau wird in Prozent der Kapazität geplant statt in Punkten und wächst
  mit der Kapazität mit. „Ausbau im Reich“ gilt für alle Systeme, auch für später eroberte; einzelne Systeme können
  einen eigenen Anteil bekommen. Optional baut ein System nur bis zu einer Zielkapazität aus und baut danach wieder
  voll Schiffe. Laufende Partien behalten ihre Ausbaupunkte als eigenen Anteil.
- **Ausbau auf der Karte (Erweitert):** Die Beschriftung zeigt den Ausbau hinter der Produktion (`P:3 ↑1`), und
  eigene Systeme sind so groß wie ihre Kapazität, statt beim Ausbau kleiner zu werden.
- **Schlachtende erklärt:** Am Ende einer Koalitionsschlacht steht, wer gewonnen hat oder wem das System bleibt,
  auch wenn keine Seite Schiffe übrig hat („… bleibt neutral“).
- **Schiffe für Verlegungen zurückgehalten:** Der Versanddialog hält die Schiffe zurück, die die Verlegungen des
  Systems in der nächsten Runde brauchen, und nennt sie („3 reserviert für Verlegungen“). Ein Haken gibt sie
  bewusst frei. Gilt in beiden Regelwerken.
- **Abgelehnte Befehle mit Grund:** Statt „Ungültiger Befehl“ nennt die Meldung den Grund, etwa zu viele Schiffe,
  kein Weg, Runde schon abgegeben oder für Verlegungen reserviert.
- **Lieferengpass mit Zahlen:** Können Verlegungen nicht voll beliefert werden, steht bei den Verlegungen des
  Systems „nur 8 von 10 Schiffen“ mit der Ursache.
- **Tutorial-Hinweise abschaltbar:** Jeder Hinweis hat einen Haken „Diesen Hinweis nicht mehr anzeigen“; er gilt
  für diesen Platz in dieser Partie. Das Tutorial in Erweitert erklärt zusätzlich Produktionsaufteilung,
  Reichweite und Bündnisse.

## 0.5.0 - 2026-11-30

- **Seltenere Galaxie-Ereignisse:** In zehn Runden treten über die ganze Partie im Mittel noch etwa 0,8 (Wenig),
  1,6 (Mittel) oder 2,6 (Viel) Ereignisse ein, bisher 1,3, 2,6 und 5,2. Bei „Wenig“ bleibt es bei höchstens einer
  Supernova. Laufende Partien würfeln ab der nächsten Runde mit den neuen Werten.
- **Neue Galaxie-Ereignisse in Klassisch, auch gute:** Verstärkung (ein System bekommt zwei bis drei Runden seiner
  Produktion auf einmal; Kriegsbegeisterung, Freiwillige oder Söldner), Aufschwung (ein System produziert dauerhaft
  ein Schiff mehr; neue Erzvorkommen, Einwanderer oder eine neue Werft) und selten Überläufer (ein nahes neutrales
  System schließt sich einem Reich an, schwache Reiche häufiger). Die Häufigkeit insgesamt bleibt, die alten
  Ereignisse sind dafür etwas seltener. Jedes neue Ereignis lässt sich unter „Details“ abwählen; es erfährt nur, wer
  es bekommt. Laufende Partien behalten ihre Auswahl und bekommen die neuen Ereignisse nicht.
- **Weniger Datenbankabfragen:** Jede Änderung an einer Partie (Befehl, Abgabe, Computerrunde) speichert den
  Spielstand jetzt mit einer einzigen Abfrage. Bisher las sie den großen Spielstand vorher zweimal, bei drei
  Änderungen in einer Anfrage also sechsmal. Die Karte liest die bestätigten Ereignisse aller Runden mit einer
  Abfrage und höchstens einmal je Anfrage, bisher bis zu viermal (Messung der Plattform vom 30.11.2026).
- **Computer Normal (Klassisch) ruhiger:** Er greift ein anderes Reich nur noch an dessen Front an, nicht mehr im
  Hinterland: Ein System, das mehr als eine Runde weiter weg liegt als das nächste System dieses Reichs, ist kein
  Ziel. Dazu hält er mehr Schiffe zu Hause (3,5 statt 3 Runden Produktion gegen einen Gegner) und greift dadurch
  mit größeren Flotten, aber etwas später an. Einfach, Anspruchsvoll und die erweiterten Regeln bleiben, wie sie
  sind.

## 0.4.0 - 2026-11-28

- **Neue Tempostufe „Alle zwei Tage“:** Partien mit mehreren Menschen können zwischen Täglich und Gemütlich eine
  Runde alle 48 Stunden wählen; fehlt nur noch einer, bleiben ihm 12 Stunden. Gemeinsame Stufe aller Plattformspiele
  (games-platform-api 0.6.0).
- **Gemeinsam angreifen mit Angriffsplan:** Ein Klick auf ein fremdes System öffnet über seinen Details den
  Angriffsplan (auf dem Handy als Blatt über der unteren Kartenhälfte): bekannte Verteidigung des Ziels, gewählte
  Quellen mit Schiffen (−/+ und „alle“), Start und Ankunft, mögliche Quellen nach Ankunft sortiert, die Summe und
  ein Knopf „Angriff planen – 45 Schiffe, Ankunft R39“. Abzeichen auf der Karte zeigen Ankunftsrunde und freie
  Schiffe („R39 · 12“) und wählen dieselben Quellen wie die Haken im Plan.
- **Ereignisse auf der Karte und nur für Betroffene:** Der Rundendurchgang zeigt kosmische Meldungen dort, wo sie
  wirken: „−3“ an der Flotte, die Schiffe verloren hat (die Karte zentriert auf ihre Position unterwegs), „−3“ am
  System nach einem Raumhafenbeben, „+1“ bzw. die neue Ankunftsrunde an allen eigenen Flotten im Hyperraum nach
  Sturm und Raum-Zeit-Erschütterung. Flüchtlinge und weitergesprungene Flotten sind hervorgehoben, fliehende Piraten
  stehen an der explodierten Sonne. Sturm und Raum-Zeit-Erschütterung erfahren nur Reiche mit Flotten im Hyperraum;
  die Supernova bleibt eine Meldung für alle.
- **Höchstens eine Supernova bei Zufall „Wenig“:** Eine Partie mit wenig Zufall bringt nur noch eine instabile Sonne
  und damit höchstens einen Piratenschwarm. Mittel und Viel bleiben, wie sie sind.
- **Verlegungen lassen vorgemerkte Schiffe in Ruhe:** Eine Produktionsverlegung nimmt keine Schiffe mehr, die ein
  späterer Start eines gemeinsamen Angriffs vorgemerkt hat. Reicht die Produktion nicht, zehrt sie nur an der freien
  Garnison; der Start fliegt dann mit allen geplanten Schiffen. Ohne Vormerkung bleibt alles wie bisher.
- **Abhängigkeiten:** Vaadin 25.3.7 (Wartungsrelease) und games-platform-api 0.6.0, gemeinsam mit dem Host.

## 0.3.3 - 2026-11-27

- **Neue Partie merkt sich die letzte Wahl:** Der Dialog beginnt mit Regeln,
  Mitspielern, Computerstärke, Tempo, Einladung, Tutorial, Karte, Zufall, Ereignissen und
  Rundenlimit der letzten neuen Partie des Kontos. Was nicht mehr passt, fällt auf die Vorgabe
  zurück; der Name wird neu gewürfelt.
- **Startkarte vor der ersten Runde:** Eine neue Partie öffnet mit einer Karte vor dem Spielfeld:
  das eigene Reich, sein Startsystem (hell auf der Karte) und die Zahl der Gegner. **Los geht’s**
  gibt die Runde frei; die Karte erscheint je Konto und Partie einmal.
- **Geführte erste Züge im Tutorial:** Neben **Runde abgeben** steht der nächste Schritt (System
  wählen und Flotte senden, Ziel anklicken, abgeben), die Startkarte erklärt eine Runde. Die
  Hinweise lassen sich für das Konto ausblenden.
- **Produktionsanzeige der Schlachtwiedergabe mit kräftigerem Kontrast.**
- **Abhängigkeiten:** SpotBugs-Plugin 6.5.15.

## 0.3.2 - 2026-11-27

- **Technischer Schlüssel der erweiterten Regeln heißt `extended`:** Bisher `spaceward`. Das betrifft
  Spielbeschreibung (`variants=classic:PRODUCTION, extended:ALPHA`), Regelfassung `extended/2.0.0`,
  Übersetzungsschlüssel und Befehle (`--rules=extended`). Gespeicherte Partien mit dem alten Schlüssel
  in Fassung 2.0.0 schreibt eine Migration um; das abgeleitete Feld `spaceward` in gespeicherten
  Ständen wird beim Lesen übergangen und nicht mehr geschrieben. Im Plattform-Host beginnt die
  Variante unter dem neuen Schlüssel mit der Stufe aus der Spielbeschreibung, solange der Host die
  Stufe nicht übernimmt.
- **Schlachtende mit Sieger:** Am Ende einer Schlacht steht über dem Gewinner groß „Sieger“, ein
  Lorbeerkranz umrahmt seine verbliebenen Schiffe. Die Produktion des umkämpften Systems steht
  oben deutlich hervorgehoben, jetzt auch für den Verteidiger, der das System verloren hat.
- **Rundenbeginn ohne Erklärtext:** Der Satz „Erst die Ereignisse der Runde durchgehen, dann sind
  Befehle frei.“ steht nur noch im Tutorial.
- **Partien allein gegen den Computer bleiben privat:** Der Dialog „Neue Partie“ zeigt „Nur auf
  Einladung“ nur noch, wenn mehr als ein Mensch mitspielt. Eine Partie gegen den Computer allein ist
  immer privat; bisher war sie ohne Haken öffentlich.
- **Texte auf SectorForces ausgerichtet:** Beschreibung auf der Plattform, Anleitung, README und
  Issue-Vorlagen nennen Starfare als Umsetzung von SectorForces (nach Galactic Empire). Hinweise auf
  Spaceward und Master of Orion sind entfernt, ebenso die Studien zu den früheren erweiterten Fassungen 1.x.
- **Beendete Partien ohne Archiv-Snapshots:** Die Liste der beendeten Partien liest die Spielstände
  nicht mehr. Titel, Ende, Tutorial, Ergebnis und Plätze legt Starfare beim Archivieren in eigenen
  Spalten und der neuen Tabelle `game_archive_seats` ab (Migration `V2_16`), die Seite schneidet die
  Datenbank zu. Bestehende Archive werden beim ersten Start einmal nachgetragen. Endet eine Partie
  während des rollenden Wechsels noch im alten Container, fehlt sie bis zum nächsten Start in der Liste
  (gewollt, kein Fehler). Mit den 7 Archiven der Produktionskopie sinkt ein Aufruf lokal von 476 ms auf
  11 ms, bei 100 Archiven von 4,1 s auf 9 ms; auf der Plattform-Spielseite `games/starfare` von rund
  520 ms auf rund 260 ms.

## 0.3.1 - 2026-11-26

- **Rundenbericht als Vorhang:** Nach einem Rundenwechsel legt sich der Bericht vor das ganze
  Spielfeld. Karte, Seitenleiste und Kopf sind abgedunkelt und nehmen keine Eingaben an; nur das
  System des offenen Ereignisses bleibt hell. Davor stehen Runde, Ereignis und die eine Handlung
  (Schlacht ansehen oder Weiter); erst nach dem letzten Ereignis hebt sich der Vorhang. Bisher stand
  das Ereignis nur oben im Bericht der Seitenleiste.
- **Schnellere Partielisten der Plattform:** Laufende, offene und eingeladene Partien kommen ohne
  Abfrage je Partie aus, die Spielvariante wird einmal je Variante geprüft, und innerhalb einer
  Seitenanfrage liest Starfare die Lobby nur einmal. „Beendete Partien“ liest nur noch die Partien
  der angefragten Seite statt aller Archive. Im Test mit 15 Partien kosteten die drei Listen einer Seite
  vorher 39 Abfragen, jetzt eine.
- **Gemeinsamer Angriff nicht doppelt:** Wurde derselbe gemeinsame Angriff zweimal geplant, waren seine
  Schiffe doppelt vorgemerkt; der zweite Plan wird jetzt abgelehnt, wenn die Garnison nicht reicht. Neue
  Tests rechnen in ganzen simulierten Partien jede Runde nach, dass keine Schiffe entstehen oder verschwinden.

## 0.3.0 - 2026-11-25

- **Erweitert neu (Regelfassung 2.0.0):** Erweitert ist jetzt Klassisch plus ausbaubare Industrie,
  begrenzte Flugreichweite mit Zwischenstationen, Bündnisse und gemeinsame Schlachten. Entfallen
  sind Metall, Förderung und Förderautomatik, Recycling, Kolonien, Schiffsforschung, der
  Planungsdialog mit drei Reglern und die Reichshinweise. Jedes System teilt seine Kapazität nur
  noch zwischen Schiffbau und Ausbau; die ersten Ausbaustufen sind günstig. In Erweitert ist der
  Bündnissieg (70 % der Systeme gemeinsam) immer möglich.
- **Alte erweiterte Partien:** Partien der Fassungen 1.x lassen sich nicht mehr öffnen. Lobby,
  beendete Partien und offene Entscheidungen der Plattform lassen sie ohne Fehler aus.
- **Computerstärke in Erweitert neu eingestellt:** Einfach spielt die Basisstrategie mit halbem
  Start, Normal die Basisstrategie mit gleichem Start, Anspruchsvoll die adaptive Industrie.
  Bisher war Einfach kaum leichter als Normal, und Normal zog Profile, die ohne Industrieausbau
  fast immer verlieren.
- **Wieder Reiter in der Seitenleiste:** Details, Flotten, Verlegungen und Bericht sind auch in der
  schmalen Seitenleiste und auf dem Telefon vier Reiter statt einer Auswahlliste.
- **Gemeinsam angreifen:** Nach dem Klick auf ein Ziel wählen die Rundenabzeichen der eigenen Systeme
  per Klick die Quellen aus; der Knopf über dem Ziel zeigt die gemeinsame Ankunft und öffnet eine kurze
  Bestätigung mit den Schiffen je Quelle. Schnellere Quellen starten automatisch später, damit alle in
  derselben Runde ankommen; ihre Schiffe verteidigen bis dahin die Garnison, sind aber vorgemerkt.
  Geplante Starts stehen im Reiter Flotten und lassen sich stornieren. Der bisherige Dialog
  „Flotten gesammelt senden“ entfällt.
- **Durchgang zu Rundenbeginn:** Schlachten, Verluste, kosmische Ereignisse mit Ort und geänderte
  gemeinsame Starts der Runde kommen nacheinander, die Karte zentriert jeweils auf den Ort. Schlachten
  öffnen die Wiedergabe, alles andere „Weiter“. Befehle und „Runde abgeben“ sind erst danach möglich.
  Nach Spielende nimmt die Karte keine Befehle mehr an (bisher „Ungültiger Befehl“).
- **Normal in Klassisch weniger aggressiv:** Normale Computer halten mehr Schiffe zur Verteidigung
  zurück, greifen etwa halb so oft an und dann mit größeren Flotten.
- **Galaxiegrößen:** Groß hat 30 statt 40 Systeme, Riesig 40 statt 64; große Partien gegen Computer
  enden damit meist innerhalb von 300 Runden.
- **Erweitert schlanker bedient:** Die Industrie hat nur noch einen Regler „Ausbau“ mit Ergebniszeile
  (Schiffe je Runde, Ausbaufortschritt, fertig in N Runden). Die Reichweite zeigt „Direkt
  erreichbar“, „Über N Stationen“ oder „Kein Weg“ statt Prozentwerten. Bündnisse haben eine feste
  Kündigungsfrist von 3 Runden. Das Spielende zeigt nur noch die gebaute Industrie.

## 0.2.19 - 2026-11-25

- **Neue Namen der Varianten:** Starfare setzt SectorForces um, mit klassischen und erweiterten Regeln.
  Die Varianten heißen jetzt **Klassisch** und **Erweitert** (bisher „SectorForces“ und „Spaceward“),
  in der Oberfläche ohne Versionsnummer. Die erweiterten Regeln bleiben in der Stufe Alpha.
- **Garnisonsreserve entfällt:** Die Reserve je System, das Feld in den Systemdetails und der Dialog
  „Reserven gesammelt setzen“ fallen weg. Versendbar ist jetzt die ganze Garnison abzüglich bereits
  vorgemerkter Sendungen; Produktionsverlegungen dürfen in beiden Regelwerken auf die ganze Garnison
  zugreifen. **Alle außer Produktion** bleibt. Gespeicherte Partien mit einer Reserve laden weiter, die
  Reserve wird dabei verworfen.
- **Grafische Systemsicht entfällt:** Das Bild mit Sternen, Planeten, Monden und Werft sowie die
  Himmelskörperbeschreibungen und Modellradien fallen aus den Systemdetails weg. Die Systemdetails
  zeigen weiter Produktion, Garnison, Flotten und Verlegungen. In erweiterten Partien stehen die
  Kolonieangaben im Bereich **Kolonie & Logistik** der Systemdetails.
- **Neuer Dialog „Neue Partie“:** Eine Seite mit Bildkarten und Klapplisten ersetzt den Assistenten
  mit Zusammenfassung. Abschnitte: Partie (zufälliger Name mit Neu-würfeln, Regeln **Klassisch** oder
  **Erweitert**, Name des Imperiums), Mitspieler (2–10 Spieler, davon Computer, Computerstärke,
  Spieltempo nur bei mehreren Menschen, „Nur auf Einladung“, Tutorial), Karte (Kartenform,
  Galaxiegröße, höchste Produktion), Zufall und aufklappbare Details (Ereignisse einzeln,
  Rundenlimit). Sind alle anderen Sitze Computer, startet die Partie sofort. Neue Partien sind
  öffentlich, außer bei „Nur auf Einladung“.
- **Computerstärke:** **Einfach**, **Normal** und **Anspruchsvoll** ersetzen die Strategiewahl je Sitz.
  In klassischen Partien mit dem Prüfstand abgestimmt: Einfach spielt die Basisstrategie mit halbem
  Start (Produktion 2, 4 Schiffe), Normal die Basisstrategie mit gleichem Start, Anspruchsvoll mit
  anderthalbfachem Start (6 und 12) und im Zweikampf verdeckt Basisstrategie oder frühen Angriff.
  Erweiterte Partien behalten vorerst ×0,75/×1/×1,25 und ihre Profile.
- **Heimat wird ausgelost:** Welcher Sitz welches Heimatsystem bekommt, entscheidet das Los. Bisher
  bekam der erste Sitz, meist der Gastgeber, die günstigste Lage.
- **Zufallsstufe:** **Kein**, **Wenig** (Vorgabe), **Mittel** und **Viel** legen Kampfzufall (0/5/10/20 %),
  Häufigkeit der Ereignisse (aus, selten, normal, neu: häufig) und die Reihenfolge mehrerer Angreifer
  gemeinsam fest.
- **Galaxiegröße:** Klein 16, Mittel 24, Groß 40 und Riesig 64 Systeme bei fester Dichte; die Karte
  wächst mit. Flotten fliegen überall gleich schnell (160 Bildpunkte je Runde, 2 bis 40 Runden),
  benachbarte Systeme liegen meist drei Runden auseinander. Karte, „Ganze Galaxie“ und „Eigenes Reich“
  passen sich an.
- **Feste Werte statt Einstellungen:** Startproduktion 4 und 8 Schiffe, Farben aus der Palette, neutrale
  Produktion von 1 bis zur gewählten Höchstproduktion (meist um die Mitte), Startausgleich nach Lage,
  Sieg bei 70 %, Zuschauer, Wiedereinstieg und Kampfdarstellung. Erweiterte Partien erlauben Bündnisse,
  Bündnissiege (70 %) und Bündnisse der Computer. Vorlagen und Revanchen übernehmen das neue Setup.
- **Ohne Bestandsschutz:** Ältere laufende Partien laden weiter, Reisezeiten richten sich aber nach der
  festen Geschwindigkeit und können sich ändern.
- **Schlankere Spieloberfläche:** Die Seitenleiste hat nur noch vier Reiter: **Details**, **Flotten**,
  **Verlegungen** und **Bericht**. **Flotten** zeigt reisende Flotten und vorgemerkte Befehle in einer
  Liste, gruppiert nach Ankunftsrunde; der Routenfilter bleibt. Der Reiter **Kontakte** entfällt, die
  letzte Aufklärung steht in den Systemdetails. **Logistik** entfällt als Kartenmodus und als Reiter samt
  Filtern, Quelle/Senke und Lieferengpass: Die Routen stehen unter **Verlegungen**, die Verlegungsbilanz
  (eingehend, Produktion, ausgehend) in den Systemdetails. In erweiterten Partien stehen Förderautomatik
  und die eigenen Systeme nach Fördereignung in den Details eines eigenen Fördersystems; die Reichshinweise
  öffnen ihre gefilterte Liste im Reiter **Details**. Im Senden-Dialog entfällt **Doppelt**, in der
  Kampfwiedergabe **Ton testen**. Der Dialog „… erobert“ nach einer gewonnenen Schlacht entfällt; die
  Wiedergabe nennt stattdessen die Produktion des Systems. Die Legende steht nur noch in der Kartenhilfe,
  auf dem Handy hinter dem Fragezeichen neben den Zoomknöpfen. Gespeicherte Logistikfilter werden
  ignoriert.

## 0.2.18 - 2026-11-24

- **Gleichzeitig ankommen, direkt auf der Karte:** Wählst du ein fremdes System oder eine eigene fliegende
  Flotte, zeigen deine Systeme mit freien Schiffen, in welcher Runde eine jetzt gesendete Flotte dort ankäme.
  Grün heißt gleichzeitig mit der Flotte, die schon unterwegs ist, gelb zu früh (mit der Zahl der Runden zum
  Warten), grau später. Gerechnet wird über die echten Routen, in Spaceward also mit Reichweite und
  Zwischenhalten. **Gemeinsam senden** über dem Ziel öffnet das gemeinsame Senden mit Ziel und passenden
  Systemen schon ausgewählt; der bisherige Knopf über den Reitern entfällt.
- **Gemeinsames Senden rechnet Routen:** Die Vorschau der Ankunftsrunden folgt in Spaceward jetzt der Route
  statt der Luftlinie, ebenso beim Bearbeiten eines Befehls.
- **Monde im Systembild:** Hauptmonde sind kleiner als ihr Planet, schattiert und stehen dicht an ihm statt
  als große weiße Scheiben daneben.

## 0.2.17 - 2026-11-24

- **Bündnisanfragen erscheinen bei den offenen Entscheidungen:** Wartet ein Bündnisvorschlag auf deine
  Stimme, zeigt die Plattform ihn neben deinem Zug als offene Antwort, mit Rundenfrist, Hinweis und
  Erinnerung. Abstimmen kannst du, solange du die Runde noch nicht abgegeben hast. Lässt du die Frist
  verstreichen, zählt das nicht als verpasster Zug, und der Vorschlag wartet in der nächsten Runde weiter.
- **Beendete Partien bleiben 90 Tage:** Eine beendete Partie kannst du 90 Tage nach ihrem Ende noch
  nachbetrachten, danach wird sie gelöscht. Wer gegen wen gespielt hat und wie es ausging, bleibt in
  deiner Statistik. Abgesagte Warteräume verschwinden wie bisher sofort.
- **Spielvarianten mit eigener Stufe:** SectorForces und Spaceward haben auf der Plattform jetzt je eine
  eigene Stufe. Spaceward ist weiter in Alpha und damit nur für Tester. Bei der Wahl der Variante
  steht „Alpha“ oder „Beta“ an Varianten, die noch nicht für alle freigegeben sind. Wer eine Variante
  nicht mehr nutzen darf, kommt auch an ihre laufenden und beendeten Partien nicht mehr heran.
- **Robuster gegen fehlerhafte Befehle:** Befehle an Systeme, die es in der Partie nicht gibt, lehnt
  Starfare ab, statt mit einem Fehler abzubrechen.
- Technisch: Vaadin 25.3.6 und games-platform-api 0.5.0.

## 0.2.16 - 2026-11-23

- **Tutorialmodus:** Beim Anlegen einer Partie lässt sie sich als Tutorial kennzeichnen. Zusammenfassung,
  Warteraum und Kopfzeile der Karte zeigen das für alle Teilnehmer; die Plattform markiert die Partie in
  Lobby und „Beendete Partien“ und lässt sie aus der Statistik. Ältere Partien sind keine Tutorials.
- **„Schiffe frei“ nur im Tutorial:** Der Hinweis auf freie Schiffe an den Systemen der Karte ist eine
  Lernhilfe und erscheint nur noch in Tutorialpartien, als gestrichelte Raute oben rechts am System.
  Die Zahl steht weiter in Systemauswahl und Seitenleiste.

## 0.2.15 - 2026-11-23

- **Alte Chat-Tabelle entfernt:** Die Tabelle des früheren eigenen Partie-Chats und ihr Zähler sind
  gelöscht. Der Chat liegt seit 0.2.13 bei der Plattform; am Spiel ändert sich nichts.

## 0.2.14 - 2026-11-23

- **Alter Partie-Chat ausgebaut:** Starfare liest und schreibt die Tabelle seines früheren eigenen Chats
  nicht mehr; der nächtliche Aufräumlauf und das Löschen mit dem Konto entfallen. Der Verlauf liegt seit
  0.2.13 bei der Plattform, die ihn auch mit dem Konto löscht. Die Tabelle selbst entfernt das nächste Release.

## 0.2.13 - 2026-11-22

- **Spring Boot 4.2.0 und Spring Modulith 2.2.0:** gleiche Versionen wie die Plattform und Frontier Lords.
- **Partie-Chat in der Plattform:** Den Chat zeigt jetzt die Plattform über der Karte und im Warteraum, auch am Telefon; der bisherige Verlauf zieht mit um. Starfare sagt nur noch, wer lesen und schreiben darf. Der eigene Start hat keinen Partie-Chat mehr.

## 0.2.12 - 2026-11-20

- **Abgabe zur Fristgrenze:** Wer „Runde beenden“ für eine Runde klickt, die die Frist gerade beendet hat,
  gibt nicht mehr ungesehen die nächste Runde ab; der Klick wird abgelehnt.
- **Filter über mehrere Geräte:** Ändert man einen Filter, schreibt Starfare nur noch diesen. Eine auf einem
  anderen Gerät gewählte Einstellung der übrigen Filter bleibt erhalten.
- **Eigene Seitenmessung entfernt:** Seitenzeiten und Abfragezahlen misst die Plattform für alle
  Spiele; Starfare protokolliert nur noch langsame Rundenauswertungen.
- **Spring Boot 4.1.3:** gleiche Version wie die Plattform und Frontier Lords.
- **Plattform-Vertrag 0.4.0:** Starfare baut gegen games-platform-api 0.4.0. Wer wegen verpasster
  Runden hinausfliegt, erscheint im Ergebnis als „wegen Nichtzug ausgeschieden“ (`TIMED_OUT`) mit
  dem Platz, den er beim Rauswurf hielt; gewinnt danach der Computer mit seinem Reich, zählt das
  nicht als sein Sieg. Bisher galt er als aufgegeben und wurde nach dem Endstand eingeordnet.
- **Beendete Partien für die Plattform:** Die Plattform kann die eigenen beendeten Partien eines
  Kontos seitenweise abfragen, neueste zuerst, mit Ende, Ergebnis und Link zur Nachbetrachtung.
  Fremde öffentliche Partien gehören nicht dazu.
- **Chat-Rechte für die Plattform:** Die Plattform fragt Starfare, wer im Chat einer Partie lesen
  oder schreiben darf, nach denselben Regeln wie Starfares eigener Chat. Karte und Warteraum
  melden, welche Partie sie zeigen.
- **Tempostufen:** Wer eine Partie für mehrere Menschen anlegt, wählt statt zweier Fristen ein
  Tempo: Live (5 Minuten je Runde, 1 Minute für den Letzten), Zügig (1 Stunde / 15 Minuten),
  Täglich (1 Tag / 6 Stunden) oder Gemütlich (3 Tage / 12 Stunden). Das Tempo steht nach dem Anlegen
  fest; die Plattform zeigt es in den Partielisten. Ältere Partien behalten ihre Fristen.
- **Hinweise der Plattform:** Starfare meldet der Plattform, wer in welcher Runde bis wann
  abgeben muss, den Start einer Partie, Einladungen und jede verpasste Rundenfrist (mit Zähler und
  ob sie zum Rauswurf führte). Daraus macht die Plattform Hinweise und Erinnerungsmails.
- **Einstellungen über die Plattform:** Geschwindigkeit, Ton, Filter und Seitenleistenbreite hält
  künftig die Plattform je Konto, damit sie auf jedem Gerät gelten. Der eigene Start speichert sie
  weiter in seiner Datenbank.
- **Als Vorlage in der Nachbetrachtung:** „Als Vorlage / Revanche“ steht bei beendeten Partien jetzt
  in der Leiste über der Karte statt auf der Archivkarte. Das Archiv ist nur noch Teil des eigenen
  Starts; in der Plattform listet künftig die Plattform die beendeten Partien.
- **Verpasste Runden zählen über die ganze Partie:** Wer zum zweiten Mal eine Rundenfrist verpasst,
  fliegt hinaus; der Computer übernimmt den Sitz endgültig, ohne Wiedereinstieg. Bisher übernahm
  der Computer erst nach drei verpassten Runden in Folge, und der Sitz ließ sich zurückholen.
- **Kein falsches Angebot zum Wiedereinstieg:** Die Lobby bietet aufgegebene und hinausgeworfene
  Sitze nicht mehr zum Beitreten an.
- **Partie-Chat nur noch lesen:** Wer eine Partie verlassen oder aufgegeben oder seinen Sitz durch
  verpasste Runden an den Computer verloren hat, liest den Chat weiter, schreibt aber nicht mehr.
  Nach dem Ende der Partie ist der Chat für alle nur noch lesbar. Der Chat zeigt dann einen Hinweis
  statt des Eingabefelds.
- **Plattform-Einbindung aufgeräumt:** Starfare meldet seine Einstellungen selbst an, ein Host
  braucht keinen Einstellungs-Scan der Starfare-Pakete mehr. Lobby, Sprachwahl, Kontomenü,
  Rechtshinweise und das Merken der Sprache gehören nur noch zum eigenen Start und fehlen im
  Spielartefakt. Starfares Stylesheets gelten nur noch auf Starfare-Seiten, nicht mehr auf den
  übrigen Seiten eines Hosts. Anzeigenamen in Listen kommen in einer Abfrage von der Plattform;
  der eigene Zwischenspeicher entfällt, Umbenennungen erscheinen sofort.
- **Aufgeben:** Neben **Verlassen** gibt es **Aufgeben**. Der Computer übernimmt das Reich bis zum
  Ende der Partie; anders als beim Verlassen gibt es keinen Weg zurück, auch wenn die Partie
  Wiedereinstieg erlaubt.
- **SectorForces nach Galactic Empire (1983):** Im Spielassistenten gibt es den neuen Abschnitt
  **Galaxie-Ereignisse und Wertung**. Alles ist zunächst aus; ältere Partien bleiben unverändert.
  - Zufallsereignisse **aus / selten / normal**, jedes Ereignis einzeln abwählbar: kosmische
    Stürme (alle Flotten eine Runde später), Raum-Zeit-Erschütterung (halbe Restflugzeit),
    mysteriöses Verschwinden von Schiffen, Raumhafenbeben und Supernova.
  - Supernova: Eine Runde vorher meldet der Bericht „Sonne instabil“, auf der Karte pulsiert das
    System. Danach ist es für immer zerstört, zählt nicht mehr zur Siegschwelle und ist kein Ziel
    mehr. Die Garnison flieht zu einem zufälligen System, Flotten auf dem Weg dorthin springen
    weiter. Heimatwelten explodieren nie.
  - Piraten (nur mit Supernova): Die Garnison einer neutralen Sonne flieht als Piratenflotte ohne
    Sitz. Gewinnt sie, wird das angegriffene System neutral.
  - **Startausgleich nach Lage:** Wer nah an Gegnern startet, bekommt mehr Schiffe; wer viele
    neutrale Systeme in der Nähe hat, weniger (zwischen halber und doppelter Startgarnison).
  - **Spielende nach Runden** (10–500): Erreicht niemand die Siegschwelle, gewinnt nach der
    letzten Runde die höchste Wertung (400 je System, 25 je stationiertes Schiff, 20 je Schiff
    unterwegs). Die letzten fünf Runden werden angekündigt; danach gibt es keine Fortsetzung.
  - Die Zusammenfassung des Assistenten nennt die aktiven Ereignisse.

- Die wirkungslosen Startprofile `economy-preview` und `research-preview` sind entfernt; neue
  Partien nutzen ohnehin immer die aktuellen Regeln.
- Diplomatie, Fortsetzung nach dem Sieg und offene Schlachten am Spielende werden ohne Browser
  bei jedem Build geprüft; die Oberfläche zählt jetzt zur Testabdeckung.

## 0.2.11 - 2026-11-19

- Die alten Sozial- und Ergebnistabellen (Freundschaften, Direktnachrichten, Sichtbarkeit, Teilnehmer,
  Sieger und Gegner der Ergebnisse) werden gelöscht; Ergebnisse, Statistik und Kontakte führt die
  Plattform. Starfare merkt sich je Partie nur noch, wann sie zuerst endete.
- Tests: Beitrittsdialog, Förderautomatik, Rundenfristen und Kartenlegende haben eigene Tests.
- Lokale Datenbank und Tests laufen auf PostgreSQL 18.7 (Version zentral als `postgresVersion` in
  `gradle.properties`, geprüft durch `verifyPostgresVersion`). Die lokale Compose-Datenbank nutzt das
  neue Volume `postgres_data18`; vorhandene Daten per Dump und Restore umziehen.

## 0.2.10 - 2026-11-18

- Starfare fasst die alten Sozial- und Ergebnistabellen nicht mehr an; ein späteres Release löscht
  sie. Die Kontolöschung entfernt weiterhin die persönlichen Anzeige-Einstellungen.
- Dokumentation beschreibt die aktuelle Spaceward-Regelfassung 1.3.0-r1.

## 0.2.9 - 2026-11-18

- Ein offener Verwalten-Dialog hält eine geschlossene Browserseite nicht mehr am Leben: Ereignisse
  anderer Partien schlugen danach mit einem Fehler fehl.
- Der Verwalten-Dialog bietet zum Einladen nur noch an, wen der Host sehen darf; wer sich vor ihm
  verbirgt, erscheint nicht mehr in der Liste und wird nicht erst beim Einladen abgelehnt.
- Intern: Der nicht mehr genutzte Abbruch-Zustand einer Partie (`active`) entfällt; ältere Spielstände
  laden unverändert.
- Tests: Diplomatie-Dialog, Archiv- und Lobbyfilter, Kartenkopf, Nachbetrachtung, Rundenbericht
  und Wirtschaftsliste haben eigene Tests; Mutationstests (PIT) für die Regelpakete stehen bereit.

## 0.2.8 - 2026-11-18

- Starfare führt keine eigene Statistik mehr (Plattform-M14): Die Seite `/starfare/statistics`, ihr
  Eintrag in der Spielnavigation und im Kontomenü des eigenen Starts entfallen. Ergebnisse und
  Statistik führt die Plattform, die das Partieende über `MatchEnded` erfährt. Archiv und
  Ergebnisdialog am Partieende bleiben.
- `game_results` merkt sich nur noch, dass eine Partie geendet hat (`V2_13` macht `game_name`
  optional). Die nicht mehr gelesenen Ergebnisdaten bleiben bis zu ihrer Löschung nach einer Sicherung
  stehen; die Kontolöschung bereinigt sie weiter.
- Das Spielartefakt enthält keine Kopie von `platform.css` und keinen Klassifikator `e2e-fixtures`
  mehr; `syncPlatformStyles` entfällt (Plattform-Z4). Starfares Kopie gilt nur noch im eigenen Start.
- Starfares eigenes Sozialmodul entfällt auch im eigenen Start: keine Freundesliste, Anwesenheit,
  Sichtbarkeitswahl und Direktnachrichten mehr, keine Seite `/starfare/social`. Der Partie-Chat
  bleibt. Die alten Tabellen bleiben bis zu ihrer Löschung nach einer Sicherung; `LegacySocialRecords`
  hält Kontolöschung und die Frist von 365 Tagen weiter ein.
- Der eigene Start braucht keine Anmeldung mehr (Plattform-Z3 b): Wer ihn startet, spielt als
  Standardkonto „Commander“ gegen den Computer. zs-identity, Mailversand, Registrierung, Kontolöschung
  und die Profile `hetzner` und `brevo` entfallen; der eigene Start ist nur noch für lokales Spielen da.
  Im Host ändert sich nichts.
- Das Partieende meldet Starfare der Plattform genau einmal je Partie, auch wenn eine Partie nach dem
  Ende noch einmal gespeichert oder geladen wird.
- Ein Release geht nur noch in Produktion, wenn seine Commit-Nachricht `[deliver]` enthält; sonst nimmt
  das nächste Host-Release die Version mit.
- Werkzeuge aktualisiert: NullAway 0.14.4, ErrorProne 2.53.0, Cucumber 8.1.0, Sonar-Plugin 7.6.

## 0.2.7 - 2026-11-17

- Das Spiel fragt Konten nur noch über games-platform-api 0.3.0 (`PlatformAccounts`: angemeldetes Konto,
  Anzeigenamen, Testerrolle; `AccountRemoved` beim Löschen eines Kontos). zs-identity gehört nur noch zum
  eigenen Start und steckt nicht mehr im Spielartefakt; im Host gilt dieselbe Testerregel wie bisher.

## 0.2.6 - 2026-11-17

- Die Migration zu den Anzeige-Einstellungen heißt `V2_12` statt `V2_10`: In Produktion ist `V2_11` seit
  Oktober eingespielt, und Flyway lehnt eine darunter einsortierte Migration ab (der Plattform-Deploy 0.1.8
  startete deshalb nicht). Ein Test hält fest, dass neue Migrationen die nächste Nummer bekommen. Lokale
  Datenbanken, die `V2_10` schon eingespielt haben, neu anlegen oder dort die Zeile `2.10` aus
  `flyway_schema_history` löschen.

## 0.2.5 - 2026-11-16

- games-platform-api 0.2.0 aus Maven Central.
- Freunde, Anwesenheit, Sichtbarkeit und Chat gehören im Plattform-Host der Plattform
  (games-platform-api 0.2.0, `PlatformFriends` und `PlatformPresence`). Das Spiel fragt nur diese
  Schnittstellen; Starfares eigene Freundesliste, Anwesenheit und Chat bleiben im eigenen Start
  (`standalone.social`) und stecken nicht mehr im Spielmodul. `/starfare/social` und der Eintrag
  „Freunde & Chat“ in der Spielleiste entfallen im Host.
- Einladen im Verwalten-Dialog: Freunde auch, wenn sie gerade nicht online sind, dazu sichtbare
  Spieler, die online sind; sortiert nach Namen. Wer sich vor dem Gastgeber verbirgt oder ihn
  blockiert, ist nicht einladbar.
- Offene Einladungen meldet Starfare an die Plattform (`MatchDirectory.invitationsOf`); die
  Plattform-Lobby zeigt sie und führt in den Warteraum.
- Anzeige-Einstellungen (Tempo, Ton, Filter, Seitenleiste) sind ein eigener Dienst des Spiels und
  brauchen keinen Eintrag in den Sozial-Einstellungen mehr (Migration V2_10). Beim Löschen eines
  Kontos gehen sie mit; Nachrichten in Starfares alten Tabellen verfallen weiter nach einem Jahr,
  auch im Host.

## 0.2.4 - 2026-11-16

- Nur der Gastgeber startet eine wartende Partie; geprüft im Dienst, nicht nur am Knopf. Hat die
  Partie keinen Gastgeber mehr, startet sie jemand mit Sitz. Vorher konnte jeder Mitspieler starten.
- Warteraum je Partie (`/starfare/match/<id>`): Plätze mit Reich und Namen, Eingeladene und freie
  Plätze, Beitreten, Einladung annehmen oder ablehnen, Starten (Gastgeber), Verwalten, Vorlage und
  Abbrechen; aktualisiert sich ohne Neuladen und führt beim Start auf die Karte. Die Plattform
  verlinkt eine noch nicht gestartete Partie dorthin, die Karte einer solchen Partie ebenso.
- Assistent „Neues Spiel“: Ein Klick daneben schließt ihn nicht mehr (nur „Abbrechen“ und Esc).
  Wahl offen (alle können beitreten) oder privat (nur Eingeladene), Vorgabe privat. Der Ersteller
  sitzt immer mit am Tisch; ohne eigenen Sitz anlegen ist ein ausdrücklicher Haken. Die
  Zusammenfassung zeigt den eigenen Namen und die gewählte Sichtbarkeit. Danach geht es in den
  Warteraum (Einzelspiel gegen die KI wie bisher direkt auf die Karte).
- Eigene Seiten für den Plattform-Host: `/starfare/new` öffnet den Assistenten, `/starfare/social`
  zeigt Freundschaftsanfragen, Einladungen, wer online ist und den Chat. Die Spielbeschreibung
  nennt `newMatchPath` und `platformLobby=true`; im eigenen Start bleibt die Lobby unverändert.
- Wer eine Einladung annimmt, erscheint mit Reich und Namen statt als „P2“.
- Eine Partie, die jemand ohne eigenen Sitz organisiert, steht in der Plattform-Lobby unter
  dessen eigenen Partien (vorher fehlte sie dort ganz).
- Lobby: „Wartet auf den Start“ statt „Wartet“, wenn alle Plätze belegt sind.
- Plattform-Vertrag `de.zettsystems:games-platform-api` (0.1.0 von Maven Central) umgesetzt: Starfare meldet dem
  Plattform-Host seine offenen und laufenden Partien je Konto (wer am Zug ist, freie Plätze,
  Sprung zur Karte), kündigt Änderungen an und meldet das Partieende mit Platzierungen (Sieger
  zuerst, dann nach gehaltenen Systemen; Aufgabe und Ausscheiden vermerkt) oder als Abbruch.
  Im eigenen Start ändert sich nichts.
- Einladen und Zurückziehen einer Einladung melden sich als Änderung der Partie; die Lobby der
  Plattform zeigt eingeladenen Konten die Partie dadurch sofort.
- Plattformschrift DM Sans wird selbst ausgeliefert (npm-Paket @fontsource-variable/dm-sans)
  statt auf die Systemschrift zurückzufallen; platform.css mit den allgemeinen Handy-Regeln
  der Plattform übernommen. starfare-mobile.css bleibt unverändert.
- Spaceward ist im Plattform-Host eine Testvariante: Neue Spaceward-Partien (Wizard,
  Vorlage, Revanche) legen nur Tester an (globale Rolle `SYSTEM_ADMIN` oder
  `GAME_TESTER` für Starfare). Andere sehen offene Spaceward-Partien nicht in der Lobby
  und können weder beitreten, zuschauen noch eingeladen werden. Eigene laufende und
  archivierte Partien bleiben vollständig spielbar. Im eigenen Start ändert sich nichts.
- Kurzbeschreibung `game.description` (DE/EN) für die Spielkarte der Plattform und
  aktuelle `platform.css`-Kopie (Willkommen, Verwaltung, Sprachwahl ohne Konto).
- Alle Seiten liegen jetzt unter `/starfare` (Lobby `/starfare`, Karte
  `/starfare/map/<id>`, Archiv und Statistik unter `/starfare/archive` und
  `/starfare/statistics`); `/` leitet zur Lobby weiter. Alte Lesezeichen auf eine
  Karte oder das Archiv sind damit ungültig. Vorbereitung für den Betrieb auf der
  gemeinsamen Spieleplattform.
- Das Spielartefakt beschreibt sich selbst (`games/starfare/game.properties`);
  Texte liegen unter `games/starfare/i18n`. Ein einbettender Host braucht keine
  Starfare-Einstellungen mehr in seiner Konfiguration.

- Die Lobby lädt entladene Einzelspieler-Partien nicht mehr vollständig aus der
  Datenbank nach, nur um sie aufzulisten. Sie zeigt die beim Entladen gemerkte
  Zusammenfassung; bisher hielt jeder Lobby-Besuch alle diese Partien wieder im Speicher.
- Die Zeitmessung zählt SQL-Abfragen je Anfrage statt über die globale
  Hibernate-Statistik, in die gleichzeitige Anfragen und Hintergrundläufe einflossen.
  Neu gemeldet werden auch schnelle Anfragen mit vielen (ab 20) oder wiederholten
  Abfragen (dieselbe ab dreimal), mit den häufigsten Abfragen im Log.
- Mit der Systemeinstellung „Bewegung reduzieren“ entfallen das Einblenden der
  Berichtskarten, das Pulsieren in der Schlachtwiedergabe und die Übergänge an den
  Sternsystemen.
- Code-Aufräumrunde nach Sonar: komplexe Methoden zerlegt (Produktionsvorgaben,
  Bergbauplanung, Karte, Routenleiste, Flottenversand), doppelte Literale als
  Konstanten, Tests auf AssertJ-Idiome, nachgetragene CSS-Regeln in ihre Selektoren
  zusammengelegt (Darstellung unverändert, per Screenshot-Vergleich geprüft).
  SpotBugs-Befunde erscheinen jetzt unter „Code scanning“ auf GitHub.

## 0.2.3 - 2026-11-02

- Der Spielassistent sieht jetzt wie ein Spiel aus: Regelvarianten erscheinen als
  Bildkarten, das Setup zeigt die Sternenverteilung live, Abschnitte tragen
  Embleme. Die Zusammenfassung zeigt Name, Variante und Kennzahlen im Kopf,
  darunter kompakte Zeilen mit Symbolen und einen Sprung zum jeweiligen Schritt.
- Kartenpanel aufgeräumt: Rückgängig, Versand, Reserven und Bündnisse sind
  Symbolknöpfe mit Tooltip in einer Reihe, die Beschriftung „Ansicht“ entfällt.
  Die Kennzahlen eines Systems sind kompakte Symbole und schließen bündig mit
  der Produktionsbox ab.
- Der Reichweitenkreis endet vor jedem System, das nicht direkt erreichbar ist.
  Maßgeblich bleibt die Markierung am Ziel: Der Kreis kann dadurch kleiner
  ausfallen als die tatsächliche Reichweite.
- Flottenkästchen tauschen bei Aktionen nicht mehr die Plätze und stehen auch
  auf gemeinsam genutzten Routen an der tatsächlichen Flugposition.
- Angesehene Schlachten tragen auf der Karte keinen Marker mehr und bleiben im
  Bericht zum Wiederansehen. Ungesehene Schlachten sind rot mit gekreuzten
  Schwertern, das gelbe „!“ steht nur noch für Engpässe der Wirtschaft. Ein solcher
  Engpass wird auch auf einem System mit angesehener Schlacht angezeigt.
- Forschung steht als Schaltfläche mit Stufe und Budget im Kopf der Karte.
- Ein gedämpftes Kästchen am Systemrand zeigt freie Schiffe, sobald es mehr sind,
  als das System pro Runde baut. Eine höhere Reserve oder geplante Flüge lassen es
  verschwinden.
- Das Produktionsbundle enthält keine Altlasten früherer Builds mehr und schrumpft
  von rund 26 MB auf rund 1 MB.

## 0.2.2 - 2026-11-02

- Der Health-Endpunkt unterscheidet jetzt `UP`, `DEGRADED` und `DOWN`: Ein nicht
  erreichbarer Mailserver meldet `DEGRADED` mit HTTP 200, das Spiel gilt nicht als
  ausgefallen. Öffentlich steht nur der Stand, Einzelheiten sieht der Administrator.
  Der Mailserver wird höchstens alle 3 Stunden geprüft, echter Versand zählt mit.
  Mailverbindungen brechen nach 10 Sekunden ab, statt unbegrenzt zu warten.
- Abhängigkeiten aktualisiert: Spring Boot 4.1.2, Vaadin 25.3.4, Identity 1.6.1,
  Spring Modulith 2.1.2, Error Prone 2.52.0, NullAway 0.14.3, SpotBugs 4.10.5,
  JaCoCo 0.8.16. Spring Boot 4.1.2 schließt veröffentlichte Sicherheitslücken in
  Tomcat und Jackson. OpenRewrite bleibt auf 7.39.0, weil die benötigte
  `rewrite-bom` 8.91.0 weiterhin nicht in Maven Central liegt.
- Neun Karten- und Flottentests laufen jetzt mit Vaadin Browserless bei jedem
  Build: Versand, Sammelbefehle, Revanche, Logistik, Stationsreisen und Bündniskämpfe.
  Zwei vollständige Selenium-Szenarien entfallen; Navigation und Bündniskämpfe
  behalten gezielte Browserprüfungen für Geometrie und JavaScript-Wiedergabe.
- Sieben Wirtschaftsabläufe laufen jetzt mit Vaadin Browserless bei jedem Build:
  Ausbau, Kolonien, Metall, Recycling, Produktionsplanung, Neuanlage und Forschung.
  Sechs vollständige Selenium-Szenarien entfallen. Handy-Forschung sowie Prüfungen
  von Wirtschaftslayout, Mond-Trefferfläche und Tastaturbedienung bleiben im Browser.

- Nach dem Anlegen einer Einzelspielerpartie öffnet sich die Karte zuverlässig,
  auch wenn sich der Wizard beim Schließen sofort von der Oberfläche löst.
- Browserless-Grundlage im normalen Testlauf: Kartenversand, Rundenaktualisierung,
  Kontowechsel und Wizard-Weiterleitung. Ein separater Browser-Rundgang sichert
  Layout und Prüfbilder bei 1366/1024 Pixeln; Smoke und Rundgang prüfen Konsolenfehler.
- Ein SVG-Favicon verhindert die bisherige fehlgeschlagene Browseranfrage nach
  einem nicht vorhandenen Symbol.

- Die eigenständige Rundenansicht unter der Adresse `round/<Spiel>` entfällt,
  sie war in der Oberfläche nirgends mehr verlinkt. Rundenbericht und
  Schlachtwiedergabe bleiben in der Kartenansicht verfügbar.

## 0.2.1 - 2026-10-29

- Neue Partien verwenden ausschließlich die aktuelle Regelfassung ihrer Variante:
  Spaceward 1.3.0-r1 mit Metallförderung, Recycling, Industrieausbau und
  Schiffsforschung, ohne Vorschauprofil oder Versionsauswahl. Vorlagen und
  Revanchen übernehmen die aktuelle Fassung; gespeicherte Partien behalten
  ihre bisherigen Regeln.

- Individuelle, reproduzierbare Modellradien im Systembild, ausdrücklich als
  fiktive Werte gekennzeichnet; gemeinsame Planet-/Mondskala und separate Sternskala.
- Freiwillige dauerhafte Förderautomatik mit globaler Vorschau und einstellbarem
  Zielvorrat. Einstellungen und Schutzvorgaben bleiben über Neustarts erhalten;
  manuelle Produktionsänderungen nehmen ein System aus der Automatik. Bestehende
  Wirtschaftsregeln, Forschungsbudgets und geschützte Verlegungen bleiben erhalten.

- Karten-Navigation mit denselben sieben Ansichten auch bei schmaler Seitenleiste;
  Sammelbefehle und Rücknahme direkt an der Seitenleiste. Partiechat direkt im
  Kartenkopf, mit erhaltenem Nachrichtenentwurf beim Schließen und ohne
  automatisches Ans-Ende-Springen beim Lesen älterer Nachrichten.
- Archiv mit hervorgehobenem Ansehen und nachgeordneter Vorlage/Revanche;
  Suchfilter und zuletzt angesehene Partie bleiben bei Rückkehr erhalten.
  Zehn-Sitz-Zusammenfassungen bieten zunächst offene, einklappbare Sitzdetails.

- Gemeinsame Schiffsforschung in der aktuellen Regelfassung 1.3.0-r1: reichsweiter Industrieanteil, steigende Stufenkosten und
  stärkere Neubauten ab der folgenden Runde. Baustufen bleiben bei Versand,
  Verlegung, Recycling, Rückkehr und Kampf erhalten. Gemischte Bestände werden
  angezeigt; Abschlüsse erscheinen im Bericht. Geschwindigkeit, Reichweite,
  Metallkosten und bestehende W6-/W7-Partien behalten ihre Regeln.

- Schiffsforschung auf Desktop und Handy geprüft; Forschungsreserve wird nicht mehr
  als Arbeitskräftemangel gemeldet. Eroberungen gleichen die Produktionspläne
  beider Reiche vor der neuen Schiffbauvorschau ab.
- Forschungsbudgets in 768 kontrollierten Partien verglichen; normales KI-Budget
  auf 10 Prozent abgestimmt, Rush bleibt bei 5 Prozent. Details und Grenzen in
  `docs/RESEARCH-EXPERIMENTS.md`.

## 0.2.0 - 2026-10-18

- **Eigene Handy-Oberfläche.** Handys erhalten eine eigene Kartenansicht: kompakter
  Kopf, Karte im Vollbild mit Zoomknöpfen und Zwei-Finger-Zoom, die Seitenleiste als
  Vollbild-Übersicht und eine Leiste zum Wechseln zwischen Karte und Übersicht. Die
  Zielwahl zeigt einen Hinweis mit Abbrechen. Der Server wählt die Oberfläche je
  Sitzung anhand des Browsers und baut nur diese; Tablets und Desktop-Rechner bleiben
  bei der gewohnten Ansicht. `?layout=mobile` bzw. `?layout=desktop` legt sie fest.
- Lobby, Spielassistent, Archiv, Statistik und alle Dialoge sind auf dem Handy
  bedienbar: nichts ragt seitlich heraus, Dialoge füllen den Bildschirm, ihre Knöpfe
  bleiben unten erreichbar, Bedienelemente sind mindestens 44 px hoch. Desktops laden
  das Handy-Stylesheet nicht.
- „Eigenes Reich“ zoomt bei wenigen Systemen nicht mehr übermäßig heran; die
  Startansicht zentriert das Heimatsystem auch, wenn die Karte erst verzögert ihre
  Größe erhält.
- Neuer Browsertest `@mobile`: Ein emuliertes iPhone bedient Assistent und Karte per
  Fingertipp, daneben prüft eine Desktop-Sitzung die gewohnte Ansicht.

## 0.1.1 - 2026-10-16

- Die Variantenkarte von SectorForces erklärt das Spiel ohne Vorwissen und nennt
  das Vorbild, das C64-Spiel Sector Forces aus den 80er-Jahren.
- Der Ergebnisdialog bietet **Bis zur vollständigen Eroberung weiterspielen** nicht
  mehr an, wenn ohnehin schon alle Systeme gefordert waren, etwa beim zweiten
  Spielende nach einer Fortsetzung. Auch der Server lehnt diese Fortsetzung ab.
- Browsertests warten auf den tatsächlichen Zustand statt auf vorab erfüllte
  Bedingungen: Klicks und Eingaben wiederholen sich, wenn Vaadin zwischendurch neu
  rendert. Das beseitigt sporadische Fehlschläge im CI.

## 0.1.0 - 2026-10-16

- Erste öffentliche Version auf hetzner-zs: Release-Pushes bauen ein Docker-Image
  (GHCR) und stoßen den Deploy in Coolify an; ein Rollback auf eine frühere Version
  ist per Workflow-Aufruf möglich.
- Registrierungs- und Passwort-Mails werden tatsächlich verschickt (Mail-Starter fehlte).
- Langsame Seiten, Bedienaktionen, Rundenauswertungen und SQL-Abfragen erscheinen
  als Warnung im Log (Schwellen `starfare.timing.slow-page-ms`, `slow-round-ms`).
- README und Anleitung nennen den Spielserver, den Plan mit SectorForces,
  Spaceward und einer Variante nach Master of Orion II sowie den Weg zu Issues.
  Neue Issue-Formulare für Fehlerberichte und Ideen; Sicherheitslücken werden
  laut `SECURITY.md` vertraulich gemeldet.

- Spaceward-Neuanlage auf W6 und W7 beschränkt; W7 ist die Vorgabe. Der Assistent
  bietet eine eigene Regelfassungswahl. SectorForces bleibt als eigene Variante
  vorausgewählt. Die Auswahl gilt auch für Vorlagen und Revanchen, ohne besonderes
  Startprofil. Ältere Spielstände bleiben unter ihren bisherigen Regeln fortsetzbar.

- Neuer interner Wirtschaftskandidat 1.2.0-w7 mit günstigen ersten Industriestufen:
  min(2C, max(2, aufrunden(C²/10))) Punkte je Stufe, ab C=20 der bisherige Preis.
  Mehrere Stufen pro Runde sind möglich; neue Kapazität wirkt ab der Folgerunde.
  Vorschau und KI verwenden den gespeicherten Regelpreis. Ältere Partien behalten
  ihre Kosten. Neue Partien bieten W7 und W6; ältere Fassungen bleiben fortsetzbar.

- Gezielter Wirtschaftsvergleich mit weiteren 1.280 Partien: frühe Einzelstufen,
  moderater und später Ausbau bei festen militärischen Heuristiken, Kosten- und
  Eroberungsvarianten sowie unabhängige Kontrollkarten. Günstige kleine Ausbauten
  wurden als W7 übernommen; übrige Modelle bleiben im Testprüfstand.

- Strategieprüfstand für W4/W5/W6 erweitert und 2.240 Studienpartien verglichen:
  Starker Dauerausbau verliert alle entschiedenen breiten W6-Zweikämpfe;
  zurückhaltender und adaptiver Ausbau gewinnen viele Partien. Ergebnisse,
  offene Verläufe und Grenzen stehen in `docs/ECONOMY-EXPERIMENTS.md`.

- Neuer interner Wirtschaftskandidat 1.2.0-w6: Bei Metallknappheit erhalten
  Werften gleiche Anteile bis zu ihrem Bedarf; übrige Anteile werden erneut
  verteilt. Vorschau, Rundenauflösung und historische Ansichten rechnen identisch.
  Gespeicherte W5-Partien behalten ihre proportionale Verteilung. Das Profil
  W6 bleibt neben W7 wählbar; ältere Fassungen bleiben fortsetzbar.

- Neue Spaceward-Partieoption **KI darf Bündnisse eingehen** (Vorgabe an). Ist sie
  aus, treten KI-Imperien keinen neuen Bündnissen bei; bestehende Verträge nach
  einer KI-Übernahme bleiben gültig. Ältere Partien behalten die bisherige Teilnahme.

- Der Spaceward-Abschlussbericht zeigt gebaute Industrie und, mit Metall,
  gefördertes und verbrauchtes Metall der Partie. Die Werte werden je Runde am
  Produktionsschritt erfasst; ältere Partien zeigen „nicht erfasst“, späterer
  Beginn oder Lücken werden gekennzeichnet.

- Spaceward-Zielwahl zeigt die direkte Reichweite als Kreis um die Quelle und
  kennzeichnet Ziele als direkt erreichbar, nur über Stationen oder ohne Weg. Der
  Versanddialog nennt die Entfernung als Anteil der direkten Reichweite.

- Spaceward-Produktion gilt sofort: Zahlenfelder, Plus/Minus und Vorgaben speichern
  direkt, der Schieberegler beim Loslassen. Entwürfe, Übernehmen, Neu prüfen und
  die Warnung vor offenen Entwürfen entfallen. Jede Funktion zeigt Punkte und Ertrag
  je Runde (z. B. „2 Punkte × 3 → 6 Metall/Runde“), Metallmangel und erschöpfte
  Vorkommen direkt am Ergebnis. Der Kopf zeigt Metallbarren, Vorrat und Änderung
  zur nächsten Runde; die Logistik nennt Fördereignung und Restvorkommen.
- 1.2.0-w5 kürzt bei weniger Schiffbau die ausgehenden Verlegungen des Systems
  anteilig und meldet jede Änderung; ältere Fassungen bleiben unverändert.

- Interner Spaceward-Wirtschaftskandidat 1.2.0-w5 für das lokale Erprobungsprofil:
  Bevölkerung wächst weiter und beschreibt die Kolonie, begrenzt aber nicht mehr
  die nutzbare Industrie. Gespeicherte Partien behalten ihre Regelversion; 1.2.0-w4
  bleibt fortsetzbar, neue Erprobungspartien verwenden 1.2.0-w5.

- Systeme bleiben zwischen Flottenstrecken erreichbar, auch bei kreuzenden Routen
  und wechselndem Zoom. Flottenlinien erhalten eine eigene Farbe; Ereignis- und
  Engpasszeichen sind größer und getrennt bedienbar.
- Kampfseiten folgen Angriff und Verteidigung. Mannschaftstexte vermitteln die
  momentane Gefechtsverfassung; Zahlen sind unter Kampfdetails erreichbar.
- Verlegungen zeigen Bearbeiten direkt neben Aufheben, auch in der Systemsicht.
  Die Schnellmenge Alle außer Produktion berücksichtigt eingehende und ausgehende
  Verlegungen zusätzlich zur Reserve.

- Metallförderung zeigt eine vereinfachte Industriezeche mit großem Seilrad
  und niedriger Werkhalle.

- Grafische Routenstreifen in Flottenversand, Flottenkarten und Details,
  sichtbare Stationszustände und passende Einstiege bei Blockaden.
  Bündniskarten zeigen Entscheidungen zuerst, erhalten Fristeingaben bei
  Aktualisierungen und bestätigen Kündigungen samt Austrittsrunde und Folgen.

- Produktionsbedienung direkt am System: fünf Schnellvorgaben, unterscheidbare
  Werft-, Förder- und Ausbauaktionen, lokale Entwürfe über Systemwechsel,
  Konfliktprüfung vor Übernahme und bewusste Abgabe mit gespeicherten Plänen.
  Reichshinweise öffnen gefilterte Logistiklisten; offene Schlachten bleiben geschützt.

- Systemgrafik mit angeschnittenen Sternen, festen Typgrößen und unterscheidbaren
  Planetenoberflächen. Gespeicherte Spaceward-Bahnen zeigen echte Entfernungsunterschiede;
  besiedelte Monde sind sichtbar und öffnen direkt die Kolonieangaben.

- Spielanzeigen verwenden Imperiumsnamen; der Kartenkopf zeigt das eigene Reich.
  Produktion zeigt eingehende Verlegungen unmittelbar in Klammern. Verlegungen
  lassen sich direkt an Quelle und Ziel zurücknehmen, auch in Spaceward.

- Wiederholbare UI-Abnahmeprüfung für Zusammenfassungskorrektur, Lobby und
  Archiv, Fristen sowie Schlachten; aktuelle Ansichtsaufnahmen für die
  persönliche Prüfung werden unter `build/ui-acceptance/` erzeugt.
- Leere Nebenaktionen in Lobbykarten ausblenden; das Ergebnisraster nutzt
  die Dialogbreite, damit Kennzahlen auf Desktop nebeneinander erscheinen.

- Flottenversand trennt Abbruch und Erfolg, behält die Quelle und vermeidet
  erzwungene Reiterwechsel. Warten und zulässiges Auflösen sind direkt an
  Flottenkarten und Details erreichbar; Reisedaten und Ankunftsliste aufklappbar.

- Systemdetails zeigen versendbare Schiffe und Versandaktionen vor dem Bild.
  Logistik, Reserve und Kolonieangaben sowie Hintergrundwissen sind lokal
  aufklappbar; geöffnete Bereiche bleiben bei Systemwechseln erhalten.

- Rechtsklick auf ein eigenes Kartensystem beginnt die Flottenzielwahl direkt,
  ohne ein zusätzliches Menü mit nur einem Eintrag.

- Verlegungsvorschau auch bei großen Garnisonen ohne Ganzzahlüberlauf anzeigen;
  Wiederherstellung und Wirtschaftsplanung vereinfachen. Vollständige lokale
  SonarQube-Prüfung mit null offenen Befunden bestanden.

- Wirtschaftsabnahme-Kandidat Spaceward 1.2.0-w4 über das lokale Startprofil
  economy-preview anlegen; normale Neuanlage bleibt bei 1.1.0. Stummer
  Wirtschaftsprüfstand mit gepaarten Karten, Förder- und Recyclingvergleichen,
  strenger Befehlsprüfung, Metallbilanz und reproduzierbaren Ergebnisdateien.
  Alle KI-Profile berücksichtigen belegte Förderkapazität bei Ausbau und Reserve.

- Interner Wirtschafts-Zwischenstand Spaceward 1.2.0-w3: bearbeitbare
  Recyclingbefehle, 70 Prozent Metallrückgewinnung mit gespeicherten Zehntelresten,
  gemeinsame Schiffsreservierung und vollständige Metallbilanz einschließlich
  Kampfverlusten. Alle acht KI-Profile nutzen legales Recycling im Hinterland.
  Bestehende Regelfassungen behalten ihr Verhalten.

- Interner Wirtschafts-Zwischenstand Spaceward 1.2.0-w2: endliche örtliche
  Metallvorkommen, reichsweite Vorräte und gemeinsame Kapazitätszuweisung für
  Förderung, Ausbau und Schiffbau. Ein Schiff kostet 1 Metall. Bei Knappheit
  erfolgt die Zuteilung proportional; Verlegungen verwenden nur tatsächlich
  vorhandene Schiffe. Systemsicht, Speicherung und historische Nachbetrachtung
  erhalten die Ressourcen. W1 und ältere Partien behalten ihre Regeln;
  öffentliche Neuanlage bleibt bei 1.1.0. Recycling folgt gesondert.
- Spielstandkopien erhalten Rundenuhr, Abgaben und Flottenzähler vollständig,
  ohne beim Kopieren künstliche Rundenwechsel auszuführen.

- Interner Wirtschafts-Zwischenstand Spaceward 1.2.0-w1: gespeicherte
  Systemqualität und Koloniewachstum begrenzen die nutzbare Industrie.
  Systemsicht, KI, Speicherung und historische Nachbetrachtung berücksichtigen
  Bevölkerung und Arbeitskräfte. Öffentliche Neuanlage bleibt bei 1.1.0;
  bestehende Partien behalten ihre Regeln. Metallförderung und Recycling folgen
  in gesonderten Regelversionen.

- KI-Strategie je Sitz im Partiewizard wählen: Basisstrategie, früher Angriff,
  Expansion, Kräftekonzentration und Verteidigung; Spaceward ergänzt drei
  Industrieprofile. Auswahl und Zusammenfassung bleiben beim Zurückgehen
  erhalten. Speicherung, Vorlagen, Revanchen und Sitzübergaben übernehmen das
  Profil; alte Spielstände verwenden weiterhin die Basisstrategie. Spiel-KI
  und Strategieprüfstand teilen die alternative Planungslogik.

- Strategieprüfstand erweitert: zurückhaltender und situationsabhängiger
  Industrieausbau sowie ausdrücklich wählbare Profile für Zweikämpfe und
  Mehrspielerläufe. Die bisherigen Versuchsvorgaben bleiben erhalten;
  Spielregeln bleiben unverändert; die Profile sind nun auch je KI-Sitz wählbar.

- Abhängigkeiten aktualisiert: Vaadin 25.3.1, Identity 1.5.0, Cucumber 8.0.4,
  WebDriverManager 6.4.0, NullAway 0.14.2 und Plugin 3.3.0, SpotBugs-Plugin
  6.5.12, ArchUnit 1.5.1 sowie Gradle 9.8.0 und JUnit-Berichtsaction 6.6.0.
  Spring-Boot-verwaltete Versionen bleiben unverändert. OpenRewrite bleibt
  wegen der nicht auflösbaren neueren Rezept-BOM auf der geprüften Paarung.

- Spaceward freigegeben (M7): Die Variante ist im Dialog „Neues Spiel“ mit
  Regelversion 1.1.0 wählbar; SectorForces bleibt vorausgewählt. Die
  Angriffsreihenfolge entfällt dort, da alle Seiten gleichzeitig kämpfen. Wirtschaft,
  Navigation, Bündnisse und gemeinsame Schlachten stehen damit in neuen Partien,
  Vorlagen und Revanchen bereit. Bestehende Partien behalten ihre Regeln;
  gespeicherte 1.0.0-Partien laufen unverändert weiter.
- Stabilerer Browser-Abnahmetest für Bündnis-Gefechte: Nach dem Neuladen wartet
  er auf den gerenderten Bericht.

- Spaceward-Regelversion 1.1.0: erlaubte Bündnisse und Bündnissiege
  getrennt je Partie wählen, mit eigenen Einzel- und Bündnisschwellen.
  Gemeinsame Ergebnisse nennen alle Sieger in Bericht, Dialog, Archiv und
  Statistik; jeder Sieger darf bis zur vollständigen Eroberung fortsetzen.
  Bestehende Partien behalten ihre Regelversion und Vorgaben. Der KI-Prüfstand
  vergleicht identische Karten mit ein- und ausgeschaltetem Bündnissieg.

- Reproduzierbarer KI-Strategieprüfstand für SectorForces und Spaceward:
  Strategiematrix mit getauschten Startplätzen, Mehrspieler- und Bündnisversuche
  sowie Vergleich einzelner Entscheidungen ab identischem Spielstand.
  Auswertungen enthalten Rundenverläufe, Befehle, Zufallsstartwerte und getrennte
  Siege, Unentschieden und Rundenlimits. Läuft ohne Oberfläche oder Datenbank;
  die reguläre KI und bestehende Spielregeln bleiben erhalten.

- Spaceward-Kampf (M6): Bündnisgruppen kämpfen gemeinsam, mehrere
  feindliche Seiten gleichzeitig. Verluste und Abschüsse werden anteilig
  ohne Doppelzählung verteilt. Eroberungsziele lassen sich vor dem Versand
  benennen; verbündete Überlebende behalten ihren Eigentümer. Berichte und
  Wiedergabe zeigen alle beteiligten Seiten. Persönliche Bestätigungen,
  Neustart, Archiv und Statistik bleiben erhalten. SectorForces behält
  seine Kampfregeln.

- Spaceward-Diplomatie (M5): gemeinsame Bündnisgruppen mit einstimmiger
  Aufnahme und vereinbarter Kündigungsfrist. Austritte zeigen eine feste
  Wirksamkeitsrunde; Friständerungen brauchen Zustimmung aller und ändern
  laufende Kündigungen nicht. Verbündete Zwischenstationen erhalten getrennte
  Flotten; Austritte führen automatisch zur geschützten Heimreise. Verträge
  und Reisephasen überstehen Neustarts. SectorForces bleibt unverändert.

- Spaceward-Navigation (M4): feste Reichweite je Partie, automatische
  Routen über eigene Zwischenstationen und eine volle Runde zum Auftanken.
  Reiseplan und Etappen bleiben nach Neuladen erhalten; Stationsverlust
  unterbricht die Weiterreise. Verlegungen und KI beachten dieselbe Wegprüfung.
  Vorschau, Flottendetails und Kartenlinien zeigen die tatsächlichen Etappen.
  SectorForces behält unbegrenzte direkte Flüge.

- Spaceward-Wirtschaft (M3): Produktion zwischen Schiffbau und Ausbau
  verteilen; Ausbaukosten 2 × aktuelle Kapazität, Maximum 50. Teilfortschritt
  und Kapazität bleiben bei Eroberung erhalten. Industriegebäude, Verteilung,
  Fortschritt und Lieferengpässe in der Systemsicht; Speicherung und historische
  Rundenstände ergänzt. SectorForces behält seine Regeln.

- Spielvarianten und feste Regelversionen: SectorForces bezeichnet die bisherigen
  Classic-Regeln (1.0.0). Der Katalog ist für weitere Varianten erweiterbar.
  Lobby, Beitritt, Verwaltung, Archiv und Statistik zeigen die Regeln;
  Vorlagen und Revanchen übernehmen sie. Alte Spielstände und Ergebnisse behalten
  SectorForces, unbekannte Regeln werden ohne Umschreibung abgewiesen.
  Statistik nach Variante filterbar; Rundenauswertung über registrierte Regelversionen.

- Classic-Bestandsschutz: feste Vergleichsszenarien für Produktion, Reserve,
  Verlegungen, Befehle, Ankünfte, Mehrparteienkampf, Sieg und Fortsetzung.
  Synthetische alte JSON-Spielstände und Archivframes sichern Speicherkompatibilität,
  Neustart und unveränderte Daten bei lesenden Ansichten ab.

- Grafische Systemsicht für Classic: auswählbare Hauptreihensterne, Doppelsonnen,
  zwei bis fünf Planeten, Monde, Zwergplaneten und Asteroidengürtel. Stabile,
  schematische Illustrationen ohne Änderung von Spielregeln oder Spielständen;
  Kriegsnebel und offene Schlachten bleiben geschützt. Werften stellen nur die
  vorhandene Schiffsproduktion dar. Astronomische Quellen sind dokumentiert.

- Deutsche Spielanleitung ergänzt und mit der README verlinkt. Nutzer- und
  Architekturdokumentation zu Siegbedingungen, Fortsetzung, Schlachtauswertung,
  Sammelaktionen und gespeicherten Einstellungen auf den aktuellen Stand gebracht.

- Desktop-Bedienung: Eingaben und Fokus bleiben bei unveränderten Aktualisierungen
  erhalten. Sichtbare Kartenknöpfe bieten Zoom, Zurücksetzen, Galaxie und eigenes
  Reich; eine Legende erklärt die Darstellung. Kartenpunkte und Aktionskacheln
  lassen sich mit Enter und Leertaste bedienen. Kontonavigation und rechtliche
  Fußzeile sind vereinheitlicht, die rechtlichen Ansichten deutsch und englisch.
- Flotten und vorgemerkte Sendebefehle haben eine gemeinsame Ankunftsvorschau
  je Ziel und Runde; Wartebefehle verschieben die Ankunft ohne Doppelzählung.
  Sendebefehle können bearbeitet und der letzte Befehlschritt derselben Runde
  zurückgenommen werden, auch nach Neuladen oder Neustart.
- Flottenversand und Garnisonsreserven können für mehrere eigene Systeme
  gemeinsam geplant werden. Ungültige oder veraltete Sammelaktionen werden
  vollständig abgelehnt. Reserven können eine feste Zahl oder eine Produktionsrunde sein.
- Bei Schlachtgeschwindigkeit „Sofort“ können alle offenen Schlachten zusammen
  bestätigt werden. Geschwindigkeit, Ton, Berichts- und Logistikfilter,
  Routensuche und Seitenleistenbreite werden je Konto dauerhaft gespeichert.
- Neue Partien speichern ihre Ausgangseinstellungen und lassen sich aus Lobby
  und Archiv als Vorlage oder Revanche mit frischer Karte anlegen. Eine Revanche
  reserviert die bisherigen menschlichen Plätze; die Teilnehmer treten selbst bei.
  Alte Partien ohne gespeicherte Ausgangseinstellungen zeigen einen Hinweis.

- Die Rundenabgabe heißt ausdrücklich „Runde abgeben“. Nach der Abgabe ist der
  Knopf gesperrt; die Rundenleiste nennt die noch fehlenden Spieler. Der Stand
  bleibt nach Neuladen erhalten und wird beim Rundenwechsel zurückgesetzt.
- Beim Herunterfahren beenden die Benachrichtigungsdienste ihre Zustellung vor
  dem Schließen der Datenbank. Präsenzabmeldungen aktualisieren dann keine
  Lobby- oder Onlineansichten mehr.

- KI-Siege zählen in der persönlichen Statistik als Niederlage. Das gespeicherte
  erste Ergebnis bleibt auch nach Fortsetzung und erneutem Spielende erhalten.
- Neue Regressionstests sichern KI-Persistenz, Rundenfristen, Siegberichte und
  lesende Kapazitätsabfragen. Browserabläufe prüfen Logistik, Mengenwahl,
  Flottenauswahl, Kartenpositionen sowie Chat und Fortsetzung mit zwei Sitzungen.

- Logistik-Reiter ist sichtbar. Flottenauswahl zeigt zuverlässig Flottendetails;
  Zoom und Kartenposition werden je Partie gespeichert.
- Verlegungsmengen und Schnellknöpfe verwenden die freie Produktionskapazität,
  auch wenn sie größer als die aktuelle Garnison ist. Ein Moduswechsel gleicht
  Zahlenfeld, Schieberegler und Vorschau miteinander ab.
- Der geöffnete Partie-Chat zeigt fremde Nachrichten unmittelbar. Chat-Nachrichten
  bauen die Karten-Seitenleiste nicht mehr neu auf.
- Siegberichte zeigen die tatsächlich geltende Siegschwelle, einschließlich
  100 Prozent nach Fortsetzung. Ältere Berichte bleiben mit der damaligen
  70-Prozent-Vorgabe lesbar.
- Die Schlachtwiedergabe übernimmt den tatsächlichen Kampfsieger aus dem Bericht;
  die Ergebnisfarbe stimmt auch bei 0:0 Restschiffen.
- Abfragen der freien Verlegungskapazität verändern den Spielstand nicht mehr
  unter dem Leselock.

- Automatisches KI-Weiterspielen speichert jede Runde einschließlich Endstand
  und Archiv. Das erste Ergebnis wird auch auf diesem Weg in der Statistik erfasst.
- Weiterspielen nach einem Sieg beginnt mit einer neuen Rundenfrist und
  benachrichtigt alle Partieansichten. Alte Ergebnisdialoge werden geschlossen;
  beim nächsten Spielende müssen offene Schlachten wieder zuerst ausgewertet werden.

- Öffentliches Impressum und Datenschutz ergänzen den Kontolöschweg. Das
  Hetzner-Profil liest Basis-URL sowie Betreiber-, Anschrift- und Kontaktdaten
  ausschließlich aus Deployment-Variablen; ohne diese Werte kann die öffentliche
  Instanz nicht starten.
- Die CI analysiert mit SonarCloud. Zwei verbleibende Methodenreferenz-Befunde
  im Host-Test sind bereinigt.

- Der Ergebnisdialog kennzeichnet das persönliche Ergebnis und den Sieger in
  dessen Fraktionsfarbe. Nach der letzten Schlacht führt die Hauptaktion in die
  Nachbetrachtung; die zweite Aktion öffnet die Lobby. Das Archiv ergänzt einen
  Filter für eigene Siege, Niederlagen und Partien ohne Sieger.

- Die Nachbetrachtung zeigt Schlacht- und Eroberungsmarken je Perspektive.
  Ein Klick springt zur gespeicherten Runde und wählt das betroffene System;
  lückenhafte Rundenzahlen werden übersprungen. Historische Stände sind als
  vollständig aufgedeckt gekennzeichnet, am Endstand gelten Perspektive und Nebel.

- Die Statistik weist Siege, Niederlagen und Unentschieden mit Zahlen und
  Bilanzbalken aus. Gegnerbilanzen und Partienhistorie erscheinen als Karten;
  Onlinezustände haben eine Textangabe.

- Der Spielassistent fragt einen Partienamen ab und prüft vor dem Anlegen eine
  Zusammenfassung der normalisierten Regeln, Startwerte und Farben. Eine
  schematische Galaxieansicht zeigt die gewählte Verteilung; Einstellungen lassen
  sich vor der endgültigen Bestätigung weiter anpassen.

- Lobby-Partiekarten zeigen freie Plätze und Teilnehmerfarben. Ihre Hauptaktion
  richtet sich nach dem eigenen Zugang; Verwaltung und Abbruch liegen gesammelt
  unter weiteren Aktionen. Der Beitrittsdialog nennt Partie und verfügbare Sitze.

- Der Logistikmodus hebt Verlegungsrouten auf der Karte hervor. Er zeigt je System
  geplanten Zufluss und Ausgang getrennt von der nächsten möglichen Lieferung,
  markiert Lieferengpässe und bietet passende Filter sowie unmittelbares Anpassen.

- Identity-Baustein auf Version 1.2.0 aus Maven Central umgestellt; der
  GitHub-Packages-Zugang ist für Build und E2E nicht mehr erforderlich.
  Damit greift der Schutz gegen Passwortraten: Nach drei falschen Passwörtern
  in Folge ist das Konto vorübergehend gesperrt, jeder weitere Versuch wartet
  länger; „Passwort vergessen“ hebt die Sperre auf. Die Anmeldung über externe
  Anbieter (OAuth2/OIDC) bringt der Baustein mit, sie bleibt abgeschaltet.
- Nachbetrachtungs-Zeitleiste verwendet für den Endmarker und seine Bewegung
  64-Bit-Arithmetik, damit die Addition am maximalen Rundenzähler nicht überläuft.
- Der Systeminspektor zeigt Garnison, Produktion sowie – sofern für das eigene
  System verfügbar – Reserve und versendbare Schiffe als gemeinsame Kennzahlen.
- Der Sendedialog zeigt die absolute Ankunftsrunde und eine grafische
  Mengen-/Kapazitätsanzeige. Flotten und Produktionsverlegungen haben passende
  Bestätigungstexte; nach einem Rundenwechsel muss der Dialog neu geöffnet werden.
- Flotten, Befehle und Produktionsverlegungen erscheinen als Routen-Karten.
  Flotten und Befehle sind nach Ankunftsrunde gruppiert und alle Listen lassen
  sich nach Quelle oder Ziel filtern.
- Rundenansicht und Karten-Seitenleiste ordnen Ereignisse gleich: offene
  Schlachten zuerst, danach Kämpfe, Verstärkungen und Produktion. Aufklappbare
  Filter zeigen Anzahlen; „Nächste offene Schlacht“ bleibt auch bei Filtern erreichbar.

- Schlachtbestätigungen bleiben auch bei identischen Ereignissen, Sortierung
  und Filtern eindeutig; bereits ausgewertete Kämpfe in der Karten-Seitenleiste
  werden nicht wegen einer anderen offenen Schlacht desselben Systems erneut offen.
- Berichte speichern gewürfelte Kampfstärken ungerundet. Die Wiedergabe zeigt
  genügend Nachkommastellen, um den entscheidenden Unterschied zu erkennen;
  ältere Berichte bleiben lesbar.
- Die Statistik lädt Teilnehmer und KI-Gegner getrennt in zwei Abfragen,
  ohne zusätzliche Abfrage je Partie und ohne kartesisches Produkt.
- Der Kartenkopf bleibt auch bei 1024 Pixeln und nach der Schlachtauswertung
  innerhalb der Seitenbreite.

- Die Schlachtwiedergabe kennzeichnet beide Seiten klar als „Du“, Gegner oder
  neutrales System. Berichts-, Flotten- und Befehlsansichten sind größer,
  kontrastreicher und stärker mit Symbolen gestaltet.
- Der Neue-Spiel-Wizard legt den Kampfzufall für die gesamte Partie zwischen
  0 und 30 % fest (Vorgabe ±10 %). Vor jedem Gefecht würfeln Angreifer und
  Verteidiger ihre Kampfstärke unabhängig; die Schlachtwiedergabe zeigt beide
  gewürfelten Werte.
- Sieg, Niederlage und offene Karte erscheinen erst nach der Bestätigung aller
  eigenen Schlachten. Auch Neuladen umgeht die Auswertung nicht mehr; die
  Reichssummen und Systemdetails verraten vorher keine Schlachtergebnisse.
- Die Trennlinie zwischen Karte und Seitenleiste ist verschiebbar; das Layout
  wurde auch bei 1024 Pixeln Breite im Browser geprüft.
- Kampfzeilen zentrieren und markieren das zugehörige System auch beim Öffnen
  der Schlachtwiedergabe.
- Flotten und vorgemerkte Befehle zeigen eine eigene Ankunftsrunden-Spalte;
  ein vorgemerkter Wartebefehl verschiebt die angezeigte Ankunft um eine Runde.
- Systemdetails und Sendeflotten-Dialog zeigen eingehende und ausgehende
  Produktionsverlegungen als Mengen pro Runde.
- Kampfgeräusche werden direkt beim Browserklick freigeschaltet, sind deutlicher
  hörbar und reagieren sofort auf den Tonschalter. Die Schlachtwiedergabe zeigt
  unregelmäßige Verlustschritte mit unveränderten Endzahlen.

- Identity-Baustein 0.9.1 (eigene Mail-Zustellung und Kopfbereich über den
  Formularen als optionale Erweiterungspunkte; für Starfare ohne Änderung).
- Die Lobby-Tabelle passt auf Desktop-Breite: Spielname und Spielerliste
  werden bei Überlänge mit „…" gekürzt, der volle Text steht im Tooltip.
- Identity-Baustein 0.8.0: Konten, Rollen und Tokens liegen im eigenen
  Datenbankschema `identity` mit eigener Migrationshistorie; der erste Start
  nach dem Update zieht die bestehenden Tabellen einmalig dorthin um.
  `spring.flyway.out-of-order` entfällt.
- Produktionsverlegungen sind als violette Kartenkanten sichtbar und lassen
  sich durch Ziehen zwischen Systemen anlegen oder ersetzen.
- Der Reiter Produktionsverlegungen bietet je Route Anpassen im vorhandenen
  Kapazitätsdialog sowie Löschen.
- Berichtssysteme erhalten Kartenmarkierungen: Berichtszeilen zentrieren die
  Karte, Markierungen öffnen die passende Berichtszeile.
- Zuschauer laufender Partien wählen nun eine Teilnehmerperspektive und den
  Kriegsnebel. Der Zugriff bleibt vollständig lesend.
- Schlachten werden aus dem Bericht heraus in einer eigenen, abschaltbar
  vertonten Wiedergabe gezeigt. Anfangs- und Endstärke animieren getrennt von
  Besitzwechseln und übrigen Berichtsergebnissen.
- Das Ergebnis einer Schlacht bleibt bis zur bewussten Bestätigung verborgen;
  ein großer Kartenmarker markiert das betroffene System bis dahin.
- Die Kampfdarstellung lässt sich im Neue-Spiel-Wizard als Vorgabe und im
  Rundenbericht je Runde zwischen Wiedergabe und Direktauswertung umschalten.
  Der erste Klick auf eine Kampfkarte schaltet den Browserton frei.
- Kartensysteme skalieren bei vollständiger Sicht nach Produktion und bei
  Sensorreichweite nach der geschätzten Produktion; unbekannte Systeme bleiben
  gleich groß.

### Added
- Unabhängige vollständige Partiearchive in `game_archives`; eine standardmäßig
  deaktivierte Bereinigung kann operative Sitzungen nach 90 Tagen entfernen,
  ohne Nachbetrachtung, Wiederholung oder Statistik zu verlieren.
- Nachrichtenverwaltung mit Lesestatus, nutzerbezogenem Archivieren von
  Unterhaltungen und einer Aufbewahrungsgrenze von 365 Tagen.
- Wiederholung im Archiv: Die Kartenansicht besitzt für neu beendete Partien
  eine Zeitleiste über die gespeicherten Kartenstände jeder Runde.
- Garnisonsreserve je eigenem System: reservierte Schiffe bleiben bei direkten
  Flotten und Produktionsverlegungen zurück. Der Sendedialog bietet „Alle
  außer Produktion“ als Schnellwahl.
- Persönliche Statistik unter `/statistics`: abgeschlossene Partien, Siege,
  Niederlagen und Bilanz je Gegner. Ergebnisse liegen dauerhaft in
  `game_results`, unabhängig von später bereinigten Spielsitzungen.
- Karten-Seitenleiste mit umschaltbaren Ansichten für Kontakte, Details,
  Flotten, Befehle, Produktionsverlegungen und Rundenbericht. System- und
  Flottenauswahl zeigt die Details neben der Karte, einschließlich Besitz- und
  Reisehistorie; neue Befehle und Züge wählen automatisch den passenden Reiter.
- Neue KI-Gegner tragen sprechende Namen. Der Spiel-Wizard nutzt auf breiten
  Bildschirmen ein zweispaltiges Layout, damit seine Erklärungen und Felder
  lesbar bleiben.
- Beim Sieg einer anderen Fraktion erhalten alle übrigen Teilnehmer eine
  Niederlagenmeldung im Rundenbericht. Startsysteme werden bei jeder
  Galaxieverteilung mit maximalem Abstand gewählt.
- Nachbetrachtung beendeter Partien: Perspektive jedes Teilnehmers einschließlich
  KI auswählen und Kriegsnebel umschalten. Ohne Nebel sind alle Systeme und
  Flotten sichtbar; die Ansicht bleibt lesend.
- Neue Partien sind privat. Der Host kann sie vor dem Start veröffentlichen;
  private Partien bleiben auf Host, Sitzinhaber und Eingeladene beschränkt.
  Direkte Kartenaufrufe prüfen die Zugriffsrechte ebenfalls.
- Archiv unter `/archive`: beendete Partien verlassen die Lobby und bleiben
  mit Sieger, Abschlusszeit und lesender Kartenansicht erreichbar. Alte
  Spielstände ohne Abschlusszeit zeigen einen unbekannten Zeitpunkt.

- Konten, Login, Registrierung mit E-Mail-Bestätigung und Passwort-Reset
  über den externen Baustein `de.zettsystems:identity-core`/`identity-vaadin`.
- Direktnachrichten werden persistiert (`direct_messages`); Einladungen
  überleben einen Server-Neustart.
- Mailpit im lokalen `docker-compose.yml`; Profil `brevo` für echten
  SMTP-Versand.
- Dependabot für GitHub Actions und Gradle (wöchentlich, gruppiert);
  Actions auf aktuelle Major-Versionen gehoben.
- Release-Workflow: Push auf `main` mit Nicht-SNAPSHOT-`appVersion` erzeugt
  Tag `v<version>` und GitHub-Release mit `starfare.jar`, danach Auto-Bump
  auf das nächste Patch-SNAPSHOT. Kein Deploy.

- Cucumber/Selenium-Smoke-Test (`./gradlew e2eTest`, CI-Job `e2e`): Konto
  anlegen, bestätigen, anmelden, Spiel anlegen, starten, eine Runde spielen.
- Sensorreichweite: eigene Systeme und Flottenziele decken Systeme in bis zu
  zwei Reiserunden auf. Dort sind Besitzer und Farbe aktuell, die Garnison nur
  grob (`~G:`); ohne Sensorkontakt bleibt die exakte, aber alte Aufklärung aus
  vergangenen Kämpfen (`G:` plus „zuletzt gesehen" im Tooltip).
- Farbwahl je Sitz im Neue-Spiel-Wizard statt einer Farbe für den Ersteller;
  doppelt gewählte Farben werden auf freie Palettenwerte ausgewichen.
- Lobby: Freitextsuche über Partie- und Spielernamen sowie ein Filter
  (alle / meine / offene / laufende / beendete Partien).
- Rundenfristen je Partie: Rundenlimit ab Rundenbeginn (Standard 5 min) und
  Nachzügler-Limit, sobald nur noch einer fehlt (Standard 1 min), beide im
  Wizard von 30 s bis 7 Tage wählbar. Ab zwei Menschen endet die Runde mit der
  ersten abgelaufenen Frist; wer sie verpasst, zieht mit den bis dahin
  erteilten Befehlen. Erst nach drei verpassten Runden in Folge übernimmt die
  KI den Sitz; erlaubt die Partie den Wiedereinstieg, kann der Spieler ihn
  zurückholen. Ersetzt `starfare.game.inactivity-timeout`.
- Eine Leiste unter dem Kopf zeigt alle Mitspieler mit Haken nach der Abgabe
  und den Countdown beim letzten Fehlenden bzw. bis zum Rundenende.
- Die KI plant ihre Züge parallel zu den Menschen auf demselben Stand und hat
  keinen Informationsvorsprung mehr; ihre Befehle laufen zusammen mit denen
  der Menschen ein.
- Neue Spielregel „Reihenfolge mehrerer Angreifer" an einem System: zufällig
  (Standard) oder stärkster zuerst.
- Rundenbericht: Kampfereignisse lassen sich per Klick mit kurzer Animation
  und Ton aufdecken.
- Wizard: Produktionsverteilung (gleichmäßig oder um die Mitte gehäuft) und
  Sternenverteilung (zufällig oder gleichmäßig) sind wählbar. Bei
  gleichmäßiger Verteilung liegt ein System je Rasterzelle und die
  Heimatsysteme werden maximal auseinandergelegt.
- Der Wizard begrenzt Produktion auf 1–20 und die Startgarnison auf 1–50;
  eine Galaxie enthält 8–120 Systeme und mindestens ein System pro Teilnehmer.
- Karte: für die laufende Runde geplante Flüge erscheinen als gestrichelte
  Bahn; Zoom und Ausschnitt überleben den Rundenwechsel.
- Produktionsverlegungen haben eine feste Größe statt „die ganze Produktion".
  Ein System darf insgesamt höchstens seine eigene Produktion plus alles,
  was per Verlegung hereinkommt, weiterleiten; mehrere Ziele teilen sich
  dieses Budget. Die Karte zeigt bei belegten Systemen die noch freie
  Produktion in Klammern, der Rest bleibt als Garnison liegen.
- Nach Spielende deckt die Karte alle Systeme auf.

### Changed
- Abhängigkeiten und Build-Werkzeuge aktualisiert, darunter Vaadin 25.2.8,
  Identity 0.7.1, Sonar-Plugin 7.5.0, JaCoCo 0.8.15,
  NullAway 0.14.1 und Gradle 9.7.1.
- Die Wiederholungszeitleiste besitzt einen expliziten Endstand; dort sind
  Teilnehmerperspektive und Kriegsnebel wieder verfügbar.
- Sonar prüft zusätzlich Frontend und Browser-Testquellen.
- OpenRewrite läuft mit einem kuratierten Satz (`ZettSystemsRecipes`,
  `CodeCleanup`, `RemoveUnusedImports`) statt der Migrations-Composites; die
  abgelehnten Recipes stehen begründet im `rewrite`-Block. Einmal über den
  Code gelaufen: Importe vereinheitlicht, qualifizierte Klassennamen ersetzt.
- `spring-security-test` durch `spring-boot-starter-security-test` ersetzt.
- Eigene Theme-Farben ersetzen undefinierte Lumo-Variablen; Statusanzeigen
  und Kartenmarkierungen erhalten kontrastreiche Hintergründe.
- Keine fest eingetragenen Datenbankzugangsdaten in der Anwendung; lokal
  liefert Docker Compose die Verbindung, der Datenbankport ist nur lokal erreichbar.
- Siegbedingung von „mehr als die Hälfte" auf 70 % aller Systeme angehoben
  (`GameConfig.VICTORY_SYSTEM_PERCENT`); neutrale Systeme zählen weiterhin
  in die Gesamtzahl. Knappe 13:11-Ausgänge entscheiden damit keine Partie
  mehr.
- Spieler werden überall über die Konto-ID referenziert; der öffentliche
  Spielername ist nur Anzeige (`zs.identity.name-mode: DISPLAY_NAME`).
  Anzeigenamen kommen aus `PlayerDirectory` (kurz gecacht).
- UI arbeitet ausschließlich auf View-Modellen (`PlayerViewState`,
  `GameSummary`); `GameService.snapshot()` entfällt, ArchUnit erzwingt
  `ui` ↛ `domain`.

### Fixed
- Schlacht-Bestätigungen werden je Konto gespeichert (`battle_acknowledgements`)
  statt nur in der Browsersitzung. Eine beendete Partie öffnet in einer neuen
  Sitzung oder auf einem anderen Gerät wieder direkt die Nachbetrachtung, statt
  erneut durch Schlachten und Ergebnisdialog zu führen.
- Der Kampfzufall entscheidet auch kleine Gefechte: Verglichen werden die
  ungerundeten Kampfstärken, gerundet wird nur für die Wiedergabe. Bisher
  endete etwa 3 gegen 3 bei ±10 % stets zugunsten des Verteidigers.
- Einladungen und Freundschaftsanfragen legen ihre Knöpfe in eine eigene
  Zeile; die Lobby scrollte mit offener Einladung seitwärts.
- Das Entladen untätiger Einzelspieler-Partien verklemmt sich nicht mehr mit
  einem gleichzeitigen Speichern; wieder geladene Partien werden erneut
  entladen. Die Lobby liest nur noch die Partie-IDs statt aller Snapshots.
- Befehle auf reinen Archivpartien werden abgelehnt statt mit „Unknown game“
  zu scheitern.
- Zwei gleiche Schlachten einer Runde lassen sich beide bestätigen.
- Die Statistik lädt die KI-Gegner aller Partien in einer Abfrage.
- Beendete Partien öffnen aus dem Archiv wieder lesend: Sitzinhaber landeten
  im Wartezustand vor dem Ergebnisdialog, mit sichtbarem „Nächste Runde" und
  ohne Nachbetrachtung. Der Wartezustand gilt nur noch für eine Ansicht, die
  das Spielende selbst miterlebt hat.
- Der Ergebnisdialog erscheint auch ohne eigene Schlacht in der letzten Runde;
  ein unbeteiligter Verlierer blieb sonst im Wartezustand hängen.
- Host-Wechsel werden dauerhaft gespeichert und nach Neustarts wiederhergestellt.
- Befehle aus alten Dialogen können beendete Partien nicht mehr verändern.
- Sitzvergabe und Persistenz laufen unter demselben Partie-Lock, damit
  gleichzeitige Beitritte keine konkurrierenden Snapshots speichern.

- Nach einem Kampf zeigt die Karte die exakte Garnison aus dem Rundenbericht
  statt der gröberen Sensorschätzung: die Reichweitenprüfung lief vor der
  Auswertung der Aufklärung, und ein angegriffenes System liegt fast immer
  in Reichweite.
- Der Siegtext nannte weiterhin 50 %; er nennt jetzt die konfigurierte Schwelle.
- Systeme am Kartenrand wurden angeschnitten: die Punkte streuten über die
  volle Fläche, sind per CSS aber um ihren halben Durchmesser zentriert.
  Neue Konstante `GameConfig.SYSTEM_MARGIN`.
- „Starten" in der Lobby führt direkt zur Karte, statt in der Lobby zu bleiben.
- Flottenbahnen zeigen beim Überfahren, dass sie anklickbar sind; Systeme
  erklären im Tooltip, ob ein Klick die Quelle wählt oder dorthin sendet.
- Lobby scrollte bei 1366 px seitwärts: die Sidebar (`VerticalLayout`) setzte
  inline `width: 100%` und überstimmte die 260-px-Regel. Der Smoke-Test
  prüft jetzt nach jedem Schritt, dass keine Ansicht seitwärts scrollt.
- Tests liefen mit einer eigenen `application.yaml`, die die
  Haupt-Konfiguration komplett verdeckte (u. a. `open-in-view`,
  Actuator-Exposure); jetzt Profil `test`.
- App-Migrationen laufen im Versionsraum `V2_x`, der Identity-Baustein in
  `V1_x` (`spring.flyway.out-of-order: true`).

### Removed
- Ungenutzte Abhängigkeiten `spring-boot-starter-validation` und Lombok.
- Eigene Benutzerverwaltung (`user_accounts`, `RegisterView`, `LoginView`).
