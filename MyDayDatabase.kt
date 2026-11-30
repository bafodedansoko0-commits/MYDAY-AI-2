package com.mydayai.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

@Database(
    entities = [
        ActivityEntity::class,
        AlarmConfigEntity::class,
        CourseConfigEntity::class,
        VoiceConfigEntity::class,
        SleepConfigEntity::class,
        AppSettingsEntity::class,
        HabitRecordEntity::class,
        HistoryLogEntity::class,
        TriggeredGuardEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MyDayDatabase : RoomDatabase() {
    abstract fun dao(): MyDayDao

    companion object {
        @Volatile
        private var INSTANCE: MyDayDatabase? = null

        fun getInstance(context: Context): MyDayDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MyDayDatabase::class.java,
                    "myday_ai.db"
                ).addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialData(getInstance(context).dao())
                        }
                    }
                }).build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun ensureSeeded(dao: MyDayDao) {
            if (dao.getAlarmConfig() == null) {
                seedInitialData(dao)
            }
        }

        private suspend fun seedInitialData(dao: MyDayDao) {
            dao.saveAlarmConfig(AlarmConfigEntity())
            dao.saveCourseConfig(CourseConfigEntity())
            dao.saveVoiceConfig(VoiceConfigEntity())
            dao.saveSleepConfig(SleepConfigEntity())
            dao.saveSettings(AppSettingsEntity(lastActiveDate = LocalDate.now().toString()))
            dao.upsertActivities(defaultActivities())
        }

        fun defaultActivities(): List<ActivityEntity> = listOf(
            ActivityEntity(
                id = "act-reveil",
                name = "Réveil",
                description = "Réveil quotidien avec sonnerie et guidage vocal.",
                startTime = "06:00",
                endTime = "06:10",
                durationMinutes = 10,
                voiceAnnouncement = "Bonjour ! Il est 6 heures. Il est temps de te réveiller. Commence par faire ton lit, puis va te laver. Je te guiderai pour la suite de ta journée.",
                priority = ActivityPriority.HAUTE,
                category = ActivityCategory.ROUTINE
            ),
            ActivityEntity(
                id = "act-lit-chambre",
                name = "Faire le lit et ranger la chambre",
                description = "Mettre de l'ordre et aérer la chambre.",
                startTime = "06:10",
                endTime = "06:20",
                durationMinutes = 10,
                voiceAnnouncement = "Il est 6 heures 10. Prends dix minutes pour faire ton lit et ranger ta chambre.",
                priority = ActivityPriority.NORMALE,
                category = ActivityCategory.ROUTINE
            ),
            ActivityEntity(
                id = "act-toilette",
                name = "Toilette et préparation personnelle",
                description = "Douche, brossage des dents et tenue prête.",
                startTime = "06:20",
                endTime = "06:30",
                durationMinutes = 10,
                voiceAnnouncement = "Il est 6 heures 20. Passe maintenant à ta toilette et à ta préparation personnelle.",
                priority = ActivityPriority.HAUTE,
                category = ActivityCategory.ROUTINE
            ),
            ActivityEntity(
                id = "act-petit-dej",
                name = "Petit-déjeuner",
                description = "Repas équilibré et hydratation.",
                startTime = "06:30",
                endTime = "06:45",
                durationMinutes = 15,
                voiceAnnouncement = "Il est 6 heures 30. C'est le moment de prendre ton petit-déjeuner.",
                priority = ActivityPriority.HAUTE,
                category = ActivityCategory.REPAS
            ),
            ActivityEntity(
                id = "act-sac",
                name = "Préparation du sac et vérification des affaires",
                description = "Cahiers, trousse et affaires scolaires vérifiés.",
                startTime = "06:45",
                endTime = "07:00",
                durationMinutes = 15,
                voiceAnnouncement = "Tu as terminé ton petit-déjeuner ? Prépare maintenant ton sac et vérifie tes affaires.",
                priority = ActivityPriority.HAUTE,
                repeatDaysCsv = "1,2,3,4,5,6",
                category = ActivityCategory.ROUTINE
            ),
            ActivityEntity(
                id = "act-depart-ecole",
                name = "Préparation au départ pour l'école",
                description = "Trajet vers l'établissement.",
                startTime = "07:00",
                endTime = "07:45",
                durationMinutes = 45,
                voiceAnnouncement = "Il est temps de te préparer pour partir à l'école.",
                priority = ActivityPriority.HAUTE,
                repeatDaysCsv = "1,2,3,4,5,6",
                category = ActivityCategory.ROUTINE
            ),
            ActivityEntity(
                id = "act-cours-semaine",
                name = "Cours — Journée scolaire",
                description = "Mode COURS prioritaire protégé (08h00 à 16h30).",
                startTime = "08:00",
                endTime = "16:30",
                durationMinutes = 510,
                voiceAnnouncement = "",
                priority = ActivityPriority.HAUTE,
                repeatDaysCsv = "1,2,3,4,5",
                category = ActivityCategory.COURS,
                isLockedCourse = true
            ),
            ActivityEntity(
                id = "act-cours-samedi",
                name = "Cours du samedi matin",
                description = "Mode COURS prioritaire protégé (08h00 à 14h30).",
                startTime = "08:00",
                endTime = "14:30",
                durationMinutes = 390,
                voiceAnnouncement = "",
                priority = ActivityPriority.HAUTE,
                repeatDaysCsv = "6",
                category = ActivityCategory.COURS,
                isLockedCourse = true
            ),
            ActivityEntity(
                id = "act-retour-samedi",
                name = "Fin des cours du samedi, retour et repos",
                description = "Reprise automatique après 14h30.",
                startTime = "14:30",
                endTime = "16:00",
                durationMinutes = 90,
                voiceAnnouncement = "Il est 14 heures 30. Fin des cours du samedi, rentre et repose-toi.",
                priority = ActivityPriority.NORMALE,
                repeatDaysCsv = "6",
                category = ActivityCategory.DETENTE
            ),
            ActivityEntity(
                id = "act-retour-semaine",
                name = "Fin des cours, retour et repos",
                description = "Reprise du programme personnel à 16h30.",
                startTime = "16:30",
                endTime = "17:30",
                durationMinutes = 60,
                voiceAnnouncement = "Il est 16 heures 30. Fin des cours ! Rentre à la maison et repose-toi.",
                priority = ActivityPriority.NORMALE,
                repeatDaysCsv = "1,2,3,4,5",
                category = ActivityCategory.DETENTE
            ),
            ActivityEntity(
                id = "act-revisions",
                name = "Révisions scolaires",
                description = "Devoirs et leçons du jour.",
                startTime = "18:00",
                endTime = "19:00",
                durationMinutes = 60,
                voiceAnnouncement = "Il est 18 heures. C'est l'heure de tes révisions scolaires.",
                priority = ActivityPriority.HAUTE,
                category = ActivityCategory.ETUDE
            ),
            ActivityEntity(
                id = "act-diner",
                name = "Dîner",
                description = "Repas du soir.",
                startTime = "19:00",
                endTime = "19:30",
                durationMinutes = 30,
                voiceAnnouncement = "Il est 19 heures. Passe à table pour ton dîner.",
                priority = ActivityPriority.HAUTE,
                category = ActivityCategory.REPAS
            ),
            ActivityEntity(
                id = "act-perso",
                name = "Activités personnelles et apprentissages",
                description = "Projets personnels et lecture.",
                startTime = "19:30",
                endTime = "20:15",
                durationMinutes = 45,
                voiceAnnouncement = "Il est 19 heures 30. Place à tes activités personnelles et apprentissages.",
                priority = ActivityPriority.NORMALE,
                category = ActivityCategory.ETUDE
            ),
            ActivityEntity(
                id = "act-prep-lendemain",
                name = "Préparation du lendemain",
                description = "Vérification de l'emploi du temps et du sac.",
                startTime = "20:15",
                endTime = "21:00",
                durationMinutes = 45,
                voiceAnnouncement = "Il est 20 heures 15. Prépare tes affaires pour demain.",
                priority = ActivityPriority.HAUTE,
                category = ActivityCategory.ROUTINE
            ),
            ActivityEntity(
                id = "act-detente",
                name = "Détente",
                description = "Temps calme avant le sommeil.",
                startTime = "21:00",
                endTime = "21:30",
                durationMinutes = 30,
                voiceAnnouncement = "Il est 21 heures. Profite de ton moment de détente.",
                priority = ActivityPriority.BASSE,
                category = ActivityCategory.DETENTE
            ),
            ActivityEntity(
                id = "act-prep-sommeil",
                name = "Préparation au sommeil",
                description = "Routine apaisante avant de dormir.",
                startTime = "21:30",
                endTime = "22:00",
                durationMinutes = 30,
                voiceAnnouncement = "Il est 21 heures 30. Prépare-toi doucement pour le coucher.",
                priority = ActivityPriority.HAUTE,
                category = ActivityCategory.SOMMEIL
            ),
            ActivityEntity(
                id = "act-coucher",
                name = "Coucher",
                description = "Activation du mode sommeil jusqu'au réveil.",
                startTime = "22:00",
                endTime = "22:15",
                durationMinutes = 15,
                voiceAnnouncement = "Il est 22 heures. Bonne nuit ! Le mode sommeil est activé.",
                priority = ActivityPriority.HAUTE,
                category = ActivityCategory.SOMMEIL
            )
        )
    }
}
