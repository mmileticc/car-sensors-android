# Izveštaj: šta merimo telefonom u automobilu i zašto

Projekat: CarSensorsTestApp (deo većeg projekta "Acoustic Car Mechanic").
Uređaj: Xiaomi Redmi Note 13 Pro+ 5G (Android 16, HyperOS 3). Telefon je u držaču na rešetki ventilacije.

Ovaj dokument objašnjava (1) koje veličine merimo, (2) zašto baš njih, (3) kako ih telefon računa,
(4) kako su sačuvane i (5) kako ćemo ih analizirati u Pythonu, uz vezu sa predmetom o analizi podataka
i tehnikama mašinskog učenja. Na kraju je spisak pitanja za profesora.

---

## 1. Cilj ove aplikacije

Ovo je **proof of concept**. Pre nego što gradimo pravu dijagnostiku kvarova, treba da znamo:

- šta telefon u automobilu uopšte "oseća" (brzina, ubrzanje, skretanje, vibracije),
- koliko je to tačno (poređenje sa GPS-om, sa brzinomerom, sa onim što vidimo golim okom),
- da li su podaci dovoljno dobri da se na njima ikad nauči nešto o stanju vozila.

Ključno: **aplikacija ne dijagnostikuje ništa.** Ona samo pouzdano snima podatke i radi nekoliko jednostavnih
izračunavanja u realnom vremenu, da bismo mogli da proverimo tačnost. Prava analiza ide naknadno, na računaru.

---

## 2. Šta merimo (senzor po senzor)

| Izvor | Šta je tačno | Frekvencija | Zašto nam treba |
|---|---|---|---|
| Akcelerometar | ubrzanje duž 3 ose telefona, m/s², **uključuje gravitaciju** | ~421 Hz | ubrzanje i kočenje, orijentacija telefona, a pre svega **vibracije** (motor, put) |
| Žiroskop | ugaona brzina oko 3 ose, rad/s | ~421 Hz | skretanje (smer i jačina), a služi i za proveru ose "napred" |
| GPS | položaj, brzina, smer, procenjena tačnost | 1 Hz | **referenca** za brzinu i putanju; ne zavisi od ostalih senzora |
| Stanje uređaja | temperatura baterije, procenat, termalni status | 1 Hz | da znamo da li se telefon zagreva i da li to kvari merenja |
| Događaji | skretanja, markeri koje ti pritisneš, start i stop | po događaju | ručne i automatske **oznake** koje kasnije koristimo kao "istinu" |

Zašto ~421 Hz? To je najveća frekvencija koju ovaj telefon daje (SENSOR_DELAY_FASTEST). Po Nikvistovoj teoremi
(vidi rečnik) vidimo frekvencije do polovine toga, dakle do ~210 Hz. Vibracije motora su u opsegu desetina
herca, pa je to više nego dovoljno.

Zašto je GPS toliko važan iako je spor (1 Hz)? Svi ostali senzori su na istom telefonu i mogu da greše zajedno.
GPS je nezavisan, pa je jedina "tačka oslonca" za brzinu.

---

## 3. Šta telefon računa u hodu (izvedene veličine)

### 3.1 Koordinatni sistem vozila
Telefon u držaču može da bude nakrivljen na razne načine. Zato računamo osu vozila:

- **Gore:** spori niskopropusni filter akcelerometra. Dok vozilo ne ubrzava mnogo, prosek akcelerometra je
  gravitacija, pa pokazuje "gore". (Android-ov TYPE_GRAVITY senzor smo isprobali i odbacili: na ovom telefonu je
  propuštao ubrzanje. Posle prelaska na sopstveni filter, korelacija sa GPS-om je skočila sa 0,17 na ~0,8 do 0,87.)
- **Napred:** poredimo horizontalno ubrzanje telefona sa ubrzanjem iz GPS-a (razlika brzina). Osa pod kojom se
  ta dva signala najbolje poklapaju je "napred". Uslovi: brzina veća od 2 m/s, jasno ubrzanje, dobra GPS tačnost.
- **Levo** je vektorski proizvod gore × napred.
- **Skretanje (yaw)** je projekcija žiroskopa na osu "gore". Pozitivno znači levo.

### 3.2 Ubrzanje i kočenje
- Iz GPS-a: razlika dve uzastopne brzine (1 Hz, gruba).
- Iz akcelerometra: projekcija na osu "napred" (brza, ali zavisi od dobre ose).
Poređenje ova dva je **provera tačnosti** same procene ose.

### 3.3 Bočno ubrzanje i provera
Bočno ubrzanje u krivini treba da bude približno **brzina × ugaona brzina** (v·ω). To je fizički zakon
(centripetalno ubrzanje), pa je to besplatna kontrola: ako se akcelerometar i žiroskop+GPS ne slažu, nešto
je pogrešno kalibrisano.

### 3.4 Detekcija skretanja
Skretanje počinje kad ugaona brzina pređe 0,05 rad/s, a završava se ispod 0,03 (dva praga, da signal ne
"trepće"). Računa se samo iznad 2 m/s. Ako je ukupni ugao ≥ 60° i trajanje < 12 s, to je **raskrsnica**,
inače **krivina**. Ugao se računa integracijom žiroskopa po vremenu.

### 3.5 Vibracije u dva opsega
Jedan signal akcelerometra razdvajamo filterima (Butterworth, drugog reda) na dva opsega:

- **Motor:** sve tri ose, iznad 10 Hz. Ovde žive obrtaji motora i njihovi harmonici.
- **Put:** samo vertikalna osa, od 1 do 10 Hz. Ovde su rupe, ležeći policajci, neravnine.

Iz oba se na svakih 100 ms računa **RMS** (koren srednjeg kvadrata, mera "jačine" vibracije). Opsezi se ne
preklapaju mnogo, ali blizu 10 Hz se dodiruju; prag od 10 Hz je prva procena, a ne gotova činjenica.

### 3.6 Markeri i obojene oblasti
Dugme **LERO** označava interval u kome auto miruje sa upaljenim motorom (početak i kraj). Dugmad **RUPA**,
**LEŽEĆI** i **OSTALO** su trenutne oznake. Pošto pritisneš kasnije nego što se udar desio, algoritam traži
povišeni deo "putnog" signala u prozoru od 5 s do 0,3 s pre pritiska i boji ga na grafiku. Referentni nivo je
medijana mirnih delova pre i posle. Pravilo: povišenje mora biti bar 0,4 m/s². Taj prag smo podigli sa 0,25
posle provere na pravoj vožnji (previše lažnih oblasti na običnom šumu puta).

---

## 4. Kako se podaci čuvaju

Folder `Documents/CarSensors/<datum_vreme>/` na telefonu, a ako se snima ekran, video je u galeriji
(`Movies/CarSensors/<isto ime>.mp4`).

| Fajl | Sadržaj |
|---|---|
| `accel.csv`, `gyro.csv` | sirovi uzorci: `t_ns, x, y, z` |
| `gps.csv` | fiksovi sa brzinom, tačnošću, smerom, visinom i izvedenim ubrzanjem |
| `derived_10hz.csv` | ono što je telefon izračunao uživo, 10 puta u sekundi (brzina, ubrzanje, skretanje, vibracije, vektori osa) |
| `device.csv` | temperatura, baterija, termalni status, 1 Hz |
| `events.csv` | skretanja, markeri, intervali mirovanja, start i stop |
| `session.json` | opis cele sesije: uređaj, senzori, konvencije, opis svakog fajla, podešavanja algoritama, sažetak |

Pravila radi lakše analize:
- Svi fajlovi koriste **isti sat** (`t_ns`, vreme od pokretanja telefona u nanosekundama), pa se mogu spajati.
- Upis je **kontinuiran** na zaseban thread i na disk ide približno svake sekunde. Ako se telefon ugasi,
  gubi se najviše poslednja sekunda.
- Format je običan CSV (tekst), da ga može otvoriti bilo šta (Excel, pandas, R).
- Na ekranu je tajmer čija je nula tačno početak snimka, pa se video i log mogu poravnati.

Količina: oko 140 MB na sat bez videa (dominiraju sirovi akcelerometar i žiroskop). Video je oko 1,8 GB/h.
Zato postoji režim "samo log": prekidač "Snimaj ekran i zvuk" na vrhu ekrana (pamti poslednji izbor,
zaključan dok sesija traje). Kad je isključen, nema videa ni mikrofona, a svi ostali fajlovi i markeri
su isti; u `session.json` polje `video` je tada `null`.

---

## 5. Šta smo dosad izmerili (prva vožnja, 7 min 19 s)

- Frekvencija senzora: 420,8 Hz, i akcelerometar i žiroskop. Jitter praktično nula (0,0001 ms), što znači
  da su uzorci ravnomerno raspoređeni, što je za spektralnu analizu veoma važno.
- GPS: 1,0001 Hz; jitter 4,6 ms; prijavljena tačnost položaja stalno 7,6 m; tačnost brzine ~±3,6 km/h.
- Brzina i pređeni put prema GPS-u su 3 do 4 km/h manji od brzinomera, što je očekivano (brzinomeri na
  automobilima namerno pokazuju više).
- Žiroskop: smer kretanja iz žiroskopa se slaže sa GPS smerom (korelacija 0,97).
- Skretanja levo i desno detektuju se dobro, uključujući promenu trake. Ima jedno poznato ograničenje:
  S-krivine se poništavaju (levo + desno daje ~0).
- Motor u mirovanju: iz spektra (FFT) procenjeno oko 852 o/min.
- Put: mirna vožnja ima medijanu putne vibracije ~0,22 m/s² (95. percentil 0,32). Udari u rupe i ležeće
  policajce dostižu 2,0 do 2,7 m/s².
- Telefon se zagrejao (`thermal_status` 3 = SEVERE). Uzrok nije utvrđen (sunce, snimanje ekrana, ili oboje).

Ograničenja koja znamo unapred:
- Držač je savitljiv, pa se **amplitude vibracija menjaju** sa držačem i položajem telefona. Zato su
  oblik spektra i odnosi opsega pouzdaniji od apsolutnih brojeva.
- Pritisak na dugme trese telefon (~0,3 s posle pritiska ignorišemo).
- GPS brzina je spora (1 Hz), pa kratke promene ubrzanja nisu vidljive.

---

## 6. Analiza u Pythonu (plan)

Analiza se radi **naknadno, na računaru**, ne na telefonu. Razlozi: lako se menja i ponavlja, ima bogate
biblioteke, i možemo da je pustimo nad više sesija odjednom.

### 6.1 Alati
- `pandas` (učitavanje CSV-a, spajanje tabela po vremenu), `numpy` (računanje nad nizovima),
- `scipy.signal` (filteri, FFT, spektrogram, Welch), `matplotlib` (grafici),
- kasnije `scikit-learn` (klasični modeli), eventualno `PyTorch` ili `TensorFlow` (neuronske mreže).

### 6.2 Korak po korak
1. **Provera ispravnosti sesije:** da li je frekvencija stabilna, ima li rupa u vremenu, `write_error`,
   kvalitet GPS-a. Ako ovo ne prođe, ostalo nema smisla.
2. **Poravnanje vremena:** svi izvori na istom satu; GPS dolazi sa zakašnjenjem, pa se koristi trenutak
   merenja, a ne prijema.
3. **Brzina i put:** poređenje sa brzinomerom (iz tvog komentara u videu) i računanje greške.
4. **Ose vozila:** korelacija GPS ubrzanja i akcelerometra; ponovno računanje osa u Pythonu da vidimo
   slaže li se sa telefonom.
5. **Skretanja:** poređenje `yaw`, putanje (smera) i v·ω sa bočnim ubrzanjem.
6. **Motor (spektralna analiza):** prozorski Furijeov prenos (STFT) daje spektrogram, tj. frekvencije kroz
   vreme. Na njemu se vide obrtaji motora kao svetle linije, a praćenjem vrha dobijamo **o/min u vremenu**.
   Za 4-taktni motor sa 4 cilindra dominantna je druga harmonika: f = 2 · o/min / 60.
7. **Put:** statistika putne vibracije po segmentima (mirovanje, konstantna brzina, ubrzanje), detekcija
   udara (vrhova), poređenje sa tvojim markerima.
8. **Izveštaj:** jedna skripta `python analyze_session.py <folder>` pravi `report.md` i PNG grafike.

### 6.3 Šta od toga je "mašinsko učenje", a šta običan račun
Većina gornjeg je **obrada signala**, determinističko računanje bez učenja. ML ima smisla kad imamo
**oznake** (labele) i kad pravilo ne možemo lako da zapišemo ručno:

| Zadatak | Tip ML-a | Oznake dolaze od | Napomena |
|---|---|---|---|
| Stanje vožnje (mirovanje, ubrzanje, kočenje, skretanje) | klasifikacija | GPS i žiroskop (automatski) | dobra vežba, mali rizik |
| Detekcija rupa i ležećih policajaca | klasifikacija događaja | tvoji markeri + SpanDetector | događaji su retki: neuravnotežene klase |
| Procena o/min iz vibracija | regresija | OBD2 (kad ga nabavimo) | klasična obrada signala je jak početni model |
| "Da li motor zvuči drugačije nego inače" | detekcija anomalija (bez nadzora) | samo zdrava vožnja | kaže da je drugačije, ne šta je kvar |
| Klasifikacija kvarova | klasifikacija | zahteva uzorke sa pravim kvarom | iz jednog zdravog auta nije moguće |

### 6.4 Zamke na koje treba pripaziti (važno za predmet)
- **Podela podataka:** deliti po **sesijama**, ne po slučajnim isečcima. Susedni isečci istog snimka su skoro
  isti, pa ako su i u treningu i u testu, model izgleda odlično a ništa ne zna (curenje podataka, *data leakage*).
- **Neuravnotežene klase:** rupa je retka u odnosu na mirnu vožnju. Tačnost (accuracy) obmanjuje; koriste se
  preciznost, odziv (recall) i F1.
- **Zbunjujući faktori:** razlika između dve sesije može poticati od držača, temperature, puta, brzine, a ne
  od kvara. Model "uči" ono što je lakše.
- **Lažna korelacija sa jednim parom:** snimak "pre i posle" popravke daje samo dva stanja.
- **Kvalitet oznaka:** tvoj marker kasni; oznaka je vremenski neprecizna.
- **Skala:** zato se pre svega uče osobine koje ne zavise od jačine (oblik spektra, odnosi opsega).
- **Pre ML-a ide istraživanje:** grafici, spektrogrami, poređenje sesija. Često se razlika vidi golim okom.

### 6.5 Veza sa predmetom
Ovaj projekat prirodno pokriva gradivo: učitavanje i čišćenje podataka, vremenske serije, obrada signala
(filteri, FFT), izdvajanje osobina (*feature extraction*), nadgledano i nenadgledano učenje, podela na
trening i test skupove, metrike, preprilagođavanje (*overfitting*).

---

## 7. Pitanja za profesora

1. Kako se pravilno deli skup vremenskih serija na trening i test kad su isečci jako međusobno povezani
   (blok-podela, unakrsna validacija po sesijama)?
2. Za vibracije motora: da li je bolje raditi sa ručno izdvojenim osobinama (spektralne amplitude, RMS po
   opsezima) ili sa spektrogramom kao slikom i konvolucionom mrežom? Koliko podataka je za to realno potrebno?
3. Kako se u praksi izvodi detekcija anomalija kad imamo samo "zdrave" primere (jednoklasna klasifikacija,
   autoenkoderi), i kako se proverava da li radi bez primera kvara?
4. Kako se tretira promenljiva amplituda koja potiče od položaja senzora (držač), a ne od vozila:
   normalizacija, osobine invarijantne na skaliranje, augmentacija?
5. Kako se procenjuje pouzdanost oznaka kad su ručne i vremenski neprecizne (šum u oznakama)?
6. Koliko nezavisnih sesija, vozila i uslova je potrebno da bi zaključak o kvaru bio statistički održiv?
7. Da li postoje javni skupovi vibracionih i zvučnih podataka motora vozila za proveru metoda?
8. Kada vredi koristiti klasične metode obrade signala (praćenje vrha u spektru), a kada učenje, na primer
   za procenu o/min?

---

## 8. Mali rečnik

- **Akcelerometar:** meri ubrzanje; u mirovanju meri gravitaciju (~9,81 m/s² naviše).
- **Žiroskop:** meri brzinu okretanja.
- **Frekvencija uzorkovanja (Hz):** koliko merenja u sekundi.
- **Nikvistova frekvencija:** polovina frekvencije uzorkovanja; najviša frekvencija koju možemo ispravno da vidimo.
- **Filter (niskopropusni, visokopropusni):** propušta samo niže, odnosno više frekvencije.
- **Butterworth:** vrsta filtera sa glatkim prelazom.
- **RMS:** koren srednje vrednosti kvadrata; mera jačine oscilovanja.
- **FFT i spektrogram:** razlažu signal na frekvencije; spektrogram to prikazuje kroz vreme.
- **Jitter:** nepravilnost u razmaku između uzoraka.
- **Korelacija:** mera koliko se dva signala poklapaju (1 = potpuno, 0 = nikako).
- **Oznaka (label):** "tačan odgovor" po kome model uči.
- **Curenje podataka:** informacija iz testa slučajno dospe u trening.
- **OBD2:** standardni dijagnostički priključak automobila; daje obrtaje, brzinu, temperaturu i kodove grešaka.
