package Sources;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.prefs.Preferences;

/** Traductions FR / EN / DE, choix mémorisé. */
public final class I18n {
    public enum Lang { FR, EN, DE }

    private static final Preferences PREFS = Preferences.userNodeForPackage(I18n.class);
    private static Lang lang = lireLangue();

    private static Lang lireLangue() {
        Lang l;
        try {
            l = Lang.valueOf(PREFS.get("lang", "EN"));
        } catch (IllegalArgumentException e) {
            l = Lang.EN;
        }
        // Boutons Oui/Non des dialogues dans la langue mémorisée, dès le
        // premier lancement, pas seulement après un changement de langue.
        Locale.setDefault(Locale.forLanguageTag(l.name().toLowerCase()));
        return l;
    }
    private static final Map<String, String[]> T = new HashMap<>();

    static {
        // clé, français, anglais, allemand
        put("title", "Gestion de pointage et congé de personnel",
                "Staff Attendance and Leave Management",
                "Anwesenheits- und Urlaubsverwaltung");
        put("employees", "Gestion des employés", "Employee management", "Mitarbeiterverwaltung");
        put("leaves", "Gestion des congés", "Leave management", "Urlaubsverwaltung");
        put("attendance", "Gestion des pointages", "Attendance management", "Anwesenheitsverwaltung");
        put("absences", "Gestion d'absence", "Absence management", "Abwesenheitsverwaltung");
        put("remaining", "Jours de congé restants", "Remaining leave days", "Verbleibende Urlaubstage");
        put("payslip", "Fiche de paie", "Payslip", "Gehaltsabrechnung");
        put("quit", "Quitter", "Quit", "Beenden");
        put("back", "Retour", "Back", "Zurück");
        put("add", "Ajouter", "Add", "Hinzufügen");
        put("edit", "Modifier", "Edit", "Ändern");
        put("delete", "Supprimer", "Delete", "Löschen");
        put("clear", "Annuler", "Cancel", "Abbrechen");
        put("search", "Rechercher", "Search", "Suchen");
        put("searchHint", "Rechercher...", "Search...", "Suchen...");
        put("clearSearch", "Effacer la recherche", "Clear search", "Suche löschen");
        put("noResults", "Aucun résultat pour cette recherche.",
                "No results for this search.", "Keine Treffer für diese Suche.");
        put("list", "Lister", "List", "Anzeigen");
        put("language", "Langue", "Language", "Sprache");
        put("employee", "Employé", "Employee", "Mitarbeiter");
        put("empNo", "N° employé", "Employee no.", "Mitarbeiter-Nr.");
        put("lastName", "Nom", "Last name", "Nachname");
        put("firstName", "Prénom", "First name", "Vorname");
        put("position", "Poste", "Position", "Position");
        put("salary", "Salaire", "Salary", "Gehalt");
        put("leaveNo", "N° congé", "Leave no.", "Urlaubs-Nr.");
        put("reason", "Motif", "Reason", "Grund");
        put("days", "Nombre de jours", "Number of days", "Anzahl Tage");
        put("requestDate", "Date de début", "Start date", "Startdatum");
        put("returnDate", "Date de fin", "End date", "Enddatum");
        put("attNo", "N° pointage", "Attendance no.", "Anwesenheits-Nr.");
        put("dateTime", "Date et heure", "Date and time", "Datum und Uhrzeit");
        put("openCard", "Ouvrir : %s", "Open: %s", "Öffnen: %s");
        put("unknownReason", "Absence sans motif", "Unjustified absence", "Unentschuldigte Abwesenheit");
        put("typeUnknown", "Absence sans motif", "Unjustified absence", "Unentschuldigte Abwesenheit");
        put("cancelLeaveDay", "Annuler le congé pour ce jour",
                "Cancel the leave for this day",
                "Urlaub für diesen Tag stornieren");
        put("cancelLeaveFull", "Annuler la durée complète du congé",
                "Cancel the whole leave duration",
                "Gesamte Urlaubsdauer stornieren");
        put("confirmAbsent", "Marquer cet employé absent ce jour-là ? Une absence sans motif d'un jour sera créée.",
                "Mark this employee absent that day? A one-day unjustified absence will be created.",
                "Diesen Mitarbeiter an diesem Tag als abwesend markieren? Eine eintägige unentschuldigte Abwesenheit wird erstellt.");
        put("present", "Présent", "Present", "Anwesend");
        put("futureDate", "Impossible de pointer une date future. Seuls aujourd'hui et les jours passés sont acceptés.",
                "You cannot record attendance for a future date. Only today and past days are accepted.",
                "Anwesenheit für ein zukünftiges Datum ist nicht möglich. Nur heute und vergangene Tage sind erlaubt.");
        put("onLeave", "Cet employé est en congé ce jour-là", "This employee is on leave that day", "Dieser Mitarbeiter ist an diesem Tag im Urlaub");
        put("alreadyPresent", "Pointage déjà enregistré ce jour-là", "Attendance already recorded that day", "Anwesenheit an diesem Tag bereits erfasst");
        put("absent", "Absent", "Absent", "Abwesend");
        put("presence", "Présence", "Presence", "Anwesenheit");
        put("time", "Heure", "Time", "Uhrzeit");
        put("absentList", "Voici la liste des employés absents à cette date :",
                "Employees absent on this date:",
                "Abwesende Mitarbeiter an diesem Datum:");
        put("remainingList", "Voici la liste des employés avec leurs jours de congés restants :",
                "Employees with their remaining leave days:",
                "Mitarbeiter mit ihren verbleibenden Urlaubstagen:");
        put("remainingNote", "Restant = quota − pris. Quota prorata : un mois compte si sous contrat le 15 (embauche après le 15 déc. = 0 cette année, 30 l'an prochain).",
                "Remaining = quota − taken. Prorated quota: a month counts if under contract on the 15th (hired after 15 Dec = 0 this year, 30 next).",
                "Verbleibend = Kontingent − genommen. Anteilig: ein Monat zählt bei Vertrag am 15. (Einstellung nach 15. Dez. = 0 dieses Jahr, 30 nächstes).");
        put("remainingDays", "Jours restants", "Remaining days", "Verbleibende Tage");
        put("quotaDays", "Quota", "Quota", "Kontingent");
        put("takenDays", "Pris", "Taken", "Genommen");
        put("askEmpNo", "Veuillez entrer le numéro de l'employé :",
                "Please enter the employee number:",
                "Bitte Mitarbeiternummer eingeben:");
        put("notFound", "Employé introuvable.", "Employee not found.", "Mitarbeiter nicht gefunden.");
        put("saved", "Enregistré.", "Saved.", "Gespeichert.");
        put("deleted", "Supprimé.", "Deleted.", "Gelöscht.");
        put("confirmDelete", "Supprimer cet enregistrement ?",
                "Delete this record?", "Diesen Eintrag löschen?");
        put("fillAll", "Veuillez remplir tous les champs.",
                "Please fill in all fields.", "Bitte alle Felder ausfüllen.");
        put("invalidNumber", "Nombre invalide.", "Invalid number.", "Ungültige Zahl.");
        put("pdfSaved", "Le PDF est enregistré. Voulez-vous l'ouvrir ?",
                "The PDF is saved. Open it?", "Das PDF ist gespeichert. Öffnen?");
        put("date", "Date", "Date", "Datum");
        put("absenceCount", "Nombre d'absences", "Number of absences", "Anzahl Abwesenheiten");
        put("amount", "Montant", "Amount", "Betrag");
        put("yes", "oui", "yes", "ja");
        put("no", "non", "no", "nein");
        put("duplicate", "Ce numéro existe déjà.", "This number already exists.",
                "Diese Nummer existiert bereits.");
        put("recordNotFound", "Enregistrement introuvable. Sélectionnez d'abord une ligne du tableau.",
                "Record not found. Select a table row first.",
                "Eintrag nicht gefunden. Bitte zuerst eine Tabellenzeile auswählen.");
        put("selectFirst", "Sélectionnez d'abord une ligne du tableau, ou entrez un numéro.",
                "Select a table row first, or enter a number.",
                "Bitte zuerst eine Tabellenzeile auswählen oder eine Nummer eingeben.");
        put("invalidDate", "Date invalide. Format attendu : jj.mm.aaaa.",
                "Invalid date. Expected format: dd.mm.yyyy.",
                "Ungültiges Datum. Erwartetes Format: TT.MM.JJJJ.");
        put("invalidDateTime", "Date et heure invalides. Format attendu : jj.mm.aaaa hh:mm.",
                "Invalid date and time. Expected format: dd.mm.yyyy hh:mm.",
                "Ungültiges Datum/Uhrzeit. Erwartetes Format: TT.MM.JJJJ hh:mm.");
        put("returnBefore", "La date de fin ne peut pas être avant la date de début.",
                "The end date cannot be before the start date.",
                "Das Enddatum darf nicht vor dem Startdatum liegen.");
        put("salaryPositive", "Le salaire doit être un nombre positif ou zéro.",
                "Salary must be zero or a positive number.",
                "Das Gehalt muss null oder positiv sein.");
        put("leaveOverlap", "Ces jours de congé existent déjà pour cet employé : un même jour ne peut pas être en congé deux fois.",
                "These leave days already exist for this employee: the same day cannot be on leave twice.",
                "Diese Urlaubstage existieren für diesen Mitarbeiter bereits: Derselbe Tag kann nicht zweimal Urlaub sein.");
        put("leaveLimit", "Limite de 30 jours de congé par an dépassée pour %d. Il reste au maximum %d jour(s) de congé pour cet employé cette année.",
                "The limit of 30 leave days per year is exceeded for %d. This employee has at most %d leave day(s) left this year.",
                "Die Grenze von 30 Urlaubstagen pro Jahr wird für %d überschritten. Dieser Mitarbeiter hat dieses Jahr noch höchstens %d Urlaubstag(e).");
        put("daysRange", "La durée du congé doit être entre 1 jour et 5 ans.",
                "Leave duration must be between 1 day and 5 years.",
                "Die Urlaubsdauer muss zwischen 1 Tag und 5 Jahren liegen.");
        put("presentValue", "Le pointage doit être « oui » ou « non ».",
                "Attendance must be \"yes\" or \"no\".",
                "Anwesenheit muss „ja“ oder „nein“ sein.");
        put("tooLong", "Un champ est trop long (32 caractères maximum).",
                "A field is too long (32 characters maximum).",
                "Ein Feld ist zu lang (maximal 32 Zeichen).");
        put("confirmDeleteEmployee",
                "Supprimer cet employé ? Ses congés et pointages seront aussi supprimés.",
                "Delete this employee? Their leave and attendance records will also be deleted.",
                "Diesen Mitarbeiter löschen? Urlaubs- und Anwesenheitseinträge werden auch gelöscht.");
        put("error", "Une erreur est survenue. Vérifiez les données saisies.",
                "An error occurred. Please check the entered data.",
                "Ein Fehler ist aufgetreten. Bitte Eingaben prüfen.");
        put("pdfSavedPath", "Le PDF est enregistré ici :\n%s\nVoulez-vous l'ouvrir ?",
                "The PDF is saved here:\n%s\nOpen it?",
                "Das PDF ist hier gespeichert:\n%s\nÖffnen?");
        put("print", "Imprimer", "Print", "Drucken");
        put("show", "Afficher", "Show", "Anzeigen");
        put("grossSalary", "Salaire brut", "Gross salary", "Bruttogehalt");
        put("deduction", "Déduction absences", "Absence deduction", "Abzug Abwesenheiten");
        put("netPay", "Net à payer", "Net pay", "Auszahlungsbetrag");
        put("payslipHint", "Choisissez un employé, puis cliquez sur Afficher pour voir sa fiche de paie ici.",
                "Choose an employee, then click Show to see the payslip here.",
                "Mitarbeiter auswählen, dann auf Anzeigen klicken, um die Gehaltsabrechnung hier zu sehen.");
        put("noEmployee", "Aucun employé. Ajoutez d'abord un employé.",
                "No employee. Add an employee first.",
                "Kein Mitarbeiter. Bitte zuerst einen Mitarbeiter hinzufügen.");
        put("unknownReserved", "« Absence sans motif » est réservé aux absences automatiques. Choisissez un autre motif.",
                "\"Unjustified absence\" is reserved for automatic absences. Choose another reason.",
                "„Unentschuldigte Abwesenheit“ ist für automatische Abwesenheiten reserviert. Bitte anderen Grund wählen.");
        put("retroPresent", "Vous pointez un jour passé (%s). Les autres employés ni présents ni en congé ce jour-là seront marqués absents sans motif. Continuer ?",
                "You are recording attendance for a past day (%s). Other employees neither present nor on leave that day will be marked as unjustified absence. Continue?",
                "Sie erfassen Anwesenheit für einen vergangenen Tag (%s). Andere Mitarbeiter, die an diesem Tag weder anwesend noch im Urlaub waren, werden als unentschuldigt abwesend markiert. Fortfahren?");
        put("leaveStartedPast", "Attention : ce congé a déjà commencé. Annuler la durée complète effacera aussi les jours déjà passés et recréditera le quota.",
                "Warning: this leave has already started. Cancelling the whole duration will also erase past days and restore the quota.",
                "Achtung: Dieser Urlaub hat bereits begonnen. Die gesamte Dauer zu stornieren löscht auch vergangene Tage und schreibt das Kontingent wieder gut.");
        put("salaryTooHigh", "Salaire trop élevé (maximum 999 999 999).",
                "Salary too high (maximum 999,999,999).",
                "Gehalt zu hoch (Maximum 999.999.999).");
        put("pdfLocked", "Impossible d'écrire le PDF. Le fichier est peut-être ouvert dans un autre programme : fermez-le puis réessayez.",
                "Could not write the PDF. The file may be open in another program: close it and try again.",
                "PDF konnte nicht geschrieben werden. Die Datei ist vielleicht in einem anderen Programm geöffnet: bitte schließen und erneut versuchen.");
        put("dbError", "La base de données est inaccessible. Fermez le logiciel s'il est déjà ouvert, puis réessayez. Une sauvegarde quotidienne se trouve dans le dossier .pointage-conge.",
                "The database is unavailable. Close the software if it is already open, then try again. A daily backup is in the .pointage-conge folder.",
                "Die Datenbank ist nicht verfügbar. Software schließen, falls sie bereits geöffnet ist, dann erneut versuchen. Eine tägliche Sicherung liegt im Ordner .pointage-conge.");
        put("holidays", "Jours fériés", "Public holidays", "Feiertage");
        put("holidayLabel", "Libellé", "Name", "Bezeichnung");
        put("hireDate", "Date d'embauche", "Hire date", "Einstellungsdatum");
        put("exitDate", "Date de sortie", "Exit date", "Austrittsdatum");
        put("archived", "Archivés", "Archived", "Archiviert");
        put("archive", "Archiver", "Archive", "Archivieren");
        put("leaveType", "Type", "Type", "Typ");
        put("typeAnnual", "Annuel", "Annual", "Jahresurlaub");
        put("typeSick", "Maladie", "Sick", "Krankheit");
        put("typeMaternity", "Maternité", "Maternity", "Mutterschaft");
        put("typeUnpaid", "Sans solde", "Unpaid", "Unbezahlt");
        put("noWorkingDay", "Ce congé ne contient aucun jour ouvré (week-end ou férié) : refusé.",
                "This leave contains no working day (weekend or holiday): refused.",
                "Dieser Urlaub enthält keinen Arbeitstag (Wochenende oder Feiertag): abgelehnt.");
        put("nonWorkingDay", "Jour non ouvré (week-end ou férié).",
                "Non-working day (weekend or holiday).",
                "Kein Arbeitstag (Wochenende oder Feiertag).");
        put("confirmRemovePresent",
                "Retirer ce présent saisi un jour non ouvré ? Aucune absence sans motif ne sera créée, c'est juste une correction.",
                "Remove this present record entered on a non-working day? No unjustified absence will be created, this is just a correction.",
                "Diese Anwesenheit an einem Ruhetag entfernen? Es wird keine unentschuldigte Abwesenheit erstellt, nur eine Korrektur.");
        put("payslipFrozenObsolete",
                "Cette fiche a déjà été imprimée : elle est figée. Les corrections rétroactives depuis l'impression ne sont pas prises en compte dans les montants affichés.",
                "This payslip was already printed: it is frozen. Retroactive corrections since printing are not reflected in the amounts shown.",
                "Diese Abrechnung wurde bereits gedruckt: Sie ist eingefroren. Rückwirkende Korrekturen seit dem Druck sind in den angezeigten Beträgen nicht enthalten.");
        put("notUnderContract", "Cet employé n'est pas sous contrat ce jour-là.",
                "This employee is not under contract that day.",
                "Dieser Mitarbeiter ist an diesem Tag nicht unter Vertrag.");
        put("confirmArchive", "Archiver cet employé ? Il disparaîtra du pointage après sa date de sortie. Son historique est conservé.",
                "Archive this employee? They will disappear from attendance after their exit date. History is kept.",
                "Diesen Mitarbeiter archivieren? Er verschwindet nach dem Austrittsdatum aus der Anwesenheit. Verlauf bleibt erhalten.");
        put("askExitDate", "Date de sortie (jj.mm.aaaa) :",
                "Exit date (dd.mm.yyyy):", "Austrittsdatum (TT.MM.JJJJ):");
        put("cancelFutureLeaves", "Des congés postérieurs à la sortie existent. Les annuler ?",
                "Leaves after the exit date exist. Cancel them?",
                "Urlaub nach dem Austrittsdatum existiert. Stornieren?");
        put("deleteRealOption", "Supprimer définitivement (aucun historique)",
                "Delete permanently (no history)",
                "Endgültig löschen (kein Verlauf)");
        put("month", "Mois", "Month", "Monat");
        put("period", "Période", "Period", "Zeitraum");
        put("monthSalary", "Salaire du mois", "Monthly salary", "Monatsgehalt");
        put("provisional", "PROVISOIRE", "PROVISIONAL", "VORLÄUFIG");
        put("futureMonth", "Mois futur refusé.", "Future month refused.",
                "Zukünftiger Monat abgelehnt.");
        put("exitBeforeHire", "La date de sortie ne peut pas être avant l'embauche.",
                "Exit date cannot be before hire date.",
                "Austrittsdatum darf nicht vor dem Einstellungsdatum liegen.");
        put("workingDay", "Jour ouvré", "Working day", "Arbeitstag");
        put("nonWorkingDayShort", "Jour non ouvré", "Non-working day", "Kein Arbeitstag");
        put("exceptionDay", "Exception", "Exception", "Ausnahme");
        put("makeWorking", "rendre ouvré", "make working", "zum Arbeitstag machen");
        put("makeNonWorking", "rendre non ouvré", "make non-working", "zum Ruhetag machen");
        put("dayToggleTip", "Cliquez pour inverser ce jour : ouvré devient non ouvré et inversement. L'exception est enregistrée pour cette date, recliquez pour annuler.",
                "Click to flip this day: working becomes non-working and vice versa. The exception is saved for this date, click again to undo.",
                "Klicken, um diesen Tag umzukehren: Arbeitstag wird Ruhetag und umgekehrt. Die Ausnahme wird für dieses Datum gespeichert, erneut klicken zum Rückgängigmachen.");
        put("confirmMakeWorking", "Rendre aujourd'hui jour ouvré exceptionnel ? %d employé(s) ni présent(s) ni en congé passeront absents sans motif aujourd'hui, comme un jour ouvré normal.",
                "Make today an exceptional working day? %d employee(s) neither present nor on leave will be marked as unjustified absence today, like a normal working day.",
                "Heute zum ausnahmsweisen Arbeitstag machen? %d Mitarbeiter, die weder anwesend noch im Urlaub sind, werden heute als unentschuldigt abwesend markiert, wie an einem normalen Arbeitstag.");
        put("confirmMakeNonWorking", "Rendre aujourd'hui jour non ouvré exceptionnel ? Les absences sans motif automatiques d'aujourd'hui seront retirées pour %d employé(s).",
                "Make today an exceptional non-working day? Today's automatic unjustified absences will be removed for %d employee(s).",
                "Heute zum ausnahmsweisen Ruhetag machen? Die automatischen unentschuldigten Abwesenheiten von heute werden für %d Mitarbeiter entfernt.");
        put("dayFlippedWorking", "Aujourd'hui est maintenant un jour ouvré.",
                "Today is now a working day.", "Heute ist jetzt ein Arbeitstag.");
        put("dayFlippedNonWorking", "Aujourd'hui est maintenant un jour non ouvré.",
                "Today is now a non-working day.", "Heute ist jetzt kein Arbeitstag.");
        put("alreadyArchived", "Cet employé est déjà archivé. Pour corriger sa date de sortie, utilisez Modifier.",
                "This employee is already archived. To fix the exit date, use Edit.",
                "Dieser Mitarbeiter ist bereits archiviert. Austrittsdatum über Bearbeiten korrigieren.");
        put("archivedDone", "Employé archivé ✓", "Employee archived ✓", "Mitarbeiter archiviert ✓");
        put("deletedDone", "Employé supprimé ✓", "Employee deleted ✓", "Mitarbeiter gelöscht ✓");
        put("archiveFuture", "Sortie enregistrée : l'employé reste actif jusqu'à sa date de sortie, puis passe en archivés.",
                "Exit saved: the employee stays active until the exit date, then moves to archived.",
                "Austritt gespeichert: Der Mitarbeiter bleibt bis zum Austrittsdatum aktiv und wird dann archiviert.");
        put("leaveOverPresent", "Un pointage présent existe déjà sur cette période. Poser ce congé le transformera en absence. Continuer ?",
                "A present record already exists in this period. Adding this leave will turn it into an absence. Continue?",
                "In diesem Zeitraum existiert bereits eine Anwesenheit. Dieser Urlaub macht daraus eine Abwesenheit. Fortfahren?");
        put("overwriteFile", "Ce fichier existe déjà. Le remplacer ?",
                "This file already exists. Replace it?",
                "Diese Datei existiert bereits. Ersetzen?");
        put("alreadySaved",
                "Cet enregistrement est déjà enregistré. Modifiez un champ pour en créer un autre, ou cliquez sur Annuler.",
                "This record is already saved. Change a field to create another one, or click Cancel.",
                "Dieser Eintrag ist bereits gespeichert. Feld ändern, um einen weiteren zu erstellen, oder Abbrechen klicken.");
        put("confirmContractClean",
                "Ce changement d'embauche/sortie retirera ou tronquera %d congé(s)/pointage(s) hors contrat. Continuer ?",
                "This hire/exit change will remove or truncate %d leave/attendance record(s) outside the contract. Continue?",
                "Diese Ein-/Austrittsänderung entfernt oder kürzt %d Urlaubs-/Anwesenheitseinträge außerhalb des Vertrags. Fortfahren?");
        put("confirmHolidayPastAdd",
                "Ce férié est dans le passé : les absences sans motif de ce jour seront retirées pour %d employé(s) et la paie de ce mois peut changer. Continuer ?",
                "This holiday is in the past: that day's unjustified absences will be removed for %d employee(s) and that month's pay may change. Continue?",
                "Dieser Feiertag liegt in der Vergangenheit: Die unentschuldigten Abwesenheiten dieses Tages werden für %d Mitarbeiter entfernt und das Gehalt dieses Monats kann sich ändern. Fortfahren?");
        put("confirmHolidayPastDelete",
                "Supprimer ce férié passé ? Ce jour redevient ouvré, mais aucune absence rétroactive ne sera créée et le décompte des congés déjà saisis ne changera pas. Continuer ?",
                "Delete this past holiday? That day becomes a working day again, but no retroactive absence will be created and already entered leave will not be recounted. Continue?",
                "Diesen vergangenen Feiertag löschen? Dieser Tag wird wieder Arbeitstag, aber es wird keine rückwirkende Abwesenheit erstellt und bereits erfasster Urlaub wird nicht neu gezählt. Fortfahren?");
        put("regularisation", "Régularisation", "Adjustment", "Korrektur");
        // Maquette fiche de paie Claude, 27 dec. 2026.
        put("proratedGross", "Salaire brut au prorata", "Prorated gross salary", "Anteiliges Bruttogehalt");
        put("unpaidLeaveLabel", "Congé sans solde", "Unpaid leave", "Unbezahlter Urlaub");
        put("payLabel", "Libellé", "Description", "Bezeichnung");
        put("payDays", "Jours", "Days", "Tage");
        put("payGain", "Gain", "Earnings", "Zugang");
        put("payDeduction", "Retenue", "Deduction", "Abzug");
        put("notWithheld", "Montant non retenu", "Amount not withheld", "Nicht einbehaltener Betrag");
        put("confirmSickOverLeave",
                "Ce certificat maladie/maternité chevauche un congé annuel ou sans solde. Il remplacera la partie chevauchante, le reste du congé sera découpé. Continuer ?",
                "This sick/maternity certificate overlaps annual or unpaid leave. It will replace the overlapping part and the rest will be split. Continue?",
                "Dieses Krankheits-/Mutterschaftsattest überschneidet Jahres- oder unbezahlten Urlaub. Es ersetzt den überschneidenden Teil, der Rest wird aufgeteilt. Fortfahren?");
        put("confirmRestoreLeave",
                "Annuler ce présent restaurera le congé annulé pour ce jour, sans absence sans motif. Continuer ?",
                "Cancelling this present record will restore the leave cancelled for this day, with no unjustified absence. Continue?",
                "Diese Anwesenheit zu stornieren stellt den für diesen Tag stornierten Urlaub wieder her, ohne unentschuldigte Abwesenheit. Fortfahren?");
        put("confirmUnarchive",
                "Désarchiver cet employé ? Sa sortie sera effacée et ses congés annulés par l'archivage seront restaurés.",
                "Unarchive this employee? The exit date will be cleared and leaves cancelled by archiving will be restored.",
                "Diesen Mitarbeiter wieder aktivieren? Das Austrittsdatum wird gelöscht und durch die Archivierung stornierter Urlaub wird wiederhergestellt.");
        put("unarchivedDone", "Employé désarchivé ✓", "Employee unarchived ✓",
                "Mitarbeiter wieder aktiv ✓");
        put("archiveRecap",
                "Archivage terminé. Absences sans motif postérieures retirées : %d. Congés futurs annulés (conservés, statut ANNULE) : %d. Jours annuels au-delà du quota prorata (%d) : %d, signalés sans retenue automatique.",
                "Archiving done. Later unjustified absences removed: %d. Future leaves cancelled (kept, status CANCELLED): %d. Annual days beyond the prorated quota (%d): %d, reported with no automatic deduction.",
                "Archivierung fertig. Spätere unentschuldigte Abwesenheiten entfernt: %d. Zukünftiger Urlaub storniert (behalten, Status STORNIERT): %d. Jahresurlaubstage über dem anteiligen Kontingent (%d): %d, gemeldet ohne automatischen Abzug.");
        put("restoreDetected",
                "Une sauvegarde plus ancienne semble avoir été restaurée. Période à ressaisir depuis le %s. Dernier numéro d'employé déjà attribué : E%02d (il ne sera pas réattribué). Fiches de paie déjà émises absentes de la base : %s. Les absences automatiques sont suspendues. Valider maintenant et reprendre ?",
                "An older backup seems to have been restored. Period to re-enter from %s. Last employee number already issued: E%02d (it will not be reused). Payslips already issued but missing from the database: %s. Automatic absences are suspended. Validate now and resume?",
                "Eine ältere Sicherung scheint wiederhergestellt worden zu sein. Zeitraum ab %s erneut erfassen. Letzte bereits vergebene Mitarbeiternummer: E%02d (wird nicht wiederverwendet). Bereits ausgestellte, in der Datenbank fehlende Gehaltsabrechnungen: %s. Automatische Abwesenheiten sind ausgesetzt. Jetzt bestätigen und fortfahren?");
    }

    private static void put(String k, String fr, String en, String de) {
        T.put(k, new String[]{fr, en, de});
    }

    private I18n() {}

    public static Lang lang() { return lang; }

    public static void setLang(Lang l) {
        lang = l;
        PREFS.put("lang", l.name());
        Locale.setDefault(Locale.forLanguageTag(l.name().toLowerCase()));
    }

    public static String t(String key) {
        String[] v = T.get(key);
        if (v == null) return key;
        return v[lang.ordinal()];
    }
}
