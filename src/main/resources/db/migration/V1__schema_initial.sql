-- =====================================================================
-- V1 : schéma initial Santé SN (reprise fidèle du schéma Prisma)
-- Sur une base existante créée par l'ancienne API Node, Flyway la marque
-- comme "baseline" (version 1) et n'exécute PAS ce script.
-- =====================================================================

CREATE TYPE "Role" AS ENUM ('patient', 'medecin', 'secretaire', 'admin');
CREATE TYPE "StatutRendezVous" AS ENUM ('en_attente', 'confirme', 'termine', 'annule', 'paye');
CREATE TYPE "TypeRendezVous" AS ENUM ('en_ligne', 'presentiel', 'prestation');
CREATE TYPE "StatutConsultation" AS ENUM ('en_attente', 'en_cours', 'termine');
CREATE TYPE "StatutPaiement" AS ENUM ('en_attente', 'paye', 'echoue', 'rembourse');
CREATE TYPE "StatutPrestation" AS ENUM ('en_attente', 'en_cours', 'termine');

CREATE TABLE "User" (
    "id" SERIAL NOT NULL,
    "email" TEXT NOT NULL,
    "password" TEXT NOT NULL,
    "name" TEXT NOT NULL,
    "avatarUrl" TEXT,
    "role" "Role" NOT NULL DEFAULT 'patient',
    "emailVerifiedAt" TIMESTAMP(3),
    "rememberToken" TEXT,
    "isArchived" BOOLEAN NOT NULL DEFAULT false,
    "archivedAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "User_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "User_email_key" ON "User"("email");

CREATE TABLE "Patient" (
    "id" SERIAL NOT NULL,
    "userId" INTEGER NOT NULL,
    "nom" TEXT NOT NULL,
    "prenom" TEXT NOT NULL,
    "telephone" TEXT NOT NULL,
    "date_naissance" TIMESTAMP(3),
    "adresse" TEXT,
    "groupe_sanguin" TEXT,
    "diabete" BOOLEAN NOT NULL DEFAULT false,
    "hypertension" BOOLEAN NOT NULL DEFAULT false,
    "hepatite" BOOLEAN NOT NULL DEFAULT false,
    "autres_pathologies" TEXT,
    "isArchived" BOOLEAN NOT NULL DEFAULT false,
    "archivedAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "Patient_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "Patient_userId_key" ON "Patient"("userId");
CREATE UNIQUE INDEX "Patient_telephone_key" ON "Patient"("telephone");

CREATE TABLE "Medecin" (
    "id" SERIAL NOT NULL,
    "userId" INTEGER NOT NULL,
    "nom" TEXT NOT NULL,
    "prenom" TEXT NOT NULL,
    "specialite" TEXT NOT NULL,
    "telephone" TEXT NOT NULL,
    "adresse" TEXT,
    "tarif_consultation" DOUBLE PRECISION NOT NULL DEFAULT 0,
    "isArchived" BOOLEAN NOT NULL DEFAULT false,
    "archivedAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "Medecin_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "Medecin_userId_key" ON "Medecin"("userId");

CREATE TABLE "Secretaire" (
    "id" SERIAL NOT NULL,
    "userId" INTEGER NOT NULL,
    "medecinId" INTEGER,
    "nom" TEXT NOT NULL,
    "prenom" TEXT NOT NULL,
    "telephone" TEXT NOT NULL,
    "isArchived" BOOLEAN NOT NULL DEFAULT false,
    "archivedAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "Secretaire_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "Secretaire_userId_key" ON "Secretaire"("userId");

CREATE TABLE "RendezVous" (
    "id" SERIAL NOT NULL,
    "numero" TEXT NOT NULL,
    "date" TIMESTAMP(3) NOT NULL,
    "heure" TEXT NOT NULL,
    "patientId" INTEGER NOT NULL,
    "medecinId" INTEGER NOT NULL,
    "type" "TypeRendezVous" NOT NULL,
    "statut" "StatutRendezVous" NOT NULL DEFAULT 'en_attente',
    "urgent_ia" BOOLEAN NOT NULL DEFAULT false,
    "motif" TEXT,
    "raison_refus" TEXT,
    "prestation_type" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "RendezVous_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "RendezVous_numero_key" ON "RendezVous"("numero");
CREATE INDEX "RendezVous_patientId_idx" ON "RendezVous"("patientId");
CREATE INDEX "RendezVous_medecinId_idx" ON "RendezVous"("medecinId");
CREATE INDEX "RendezVous_date_idx" ON "RendezVous"("date");
CREATE INDEX "RendezVous_statut_idx" ON "RendezVous"("statut");
CREATE INDEX "RendezVous_urgent_ia_statut_idx" ON "RendezVous"("urgent_ia", "statut");

CREATE TABLE "RendezVousTransitionLog" (
    "id" SERIAL NOT NULL,
    "rendezVousId" INTEGER NOT NULL,
    "fromStatut" "StatutRendezVous",
    "toStatut" "StatutRendezVous" NOT NULL,
    "actorRole" "Role",
    "actorUserId" INTEGER,
    "reason" TEXT,
    "metadata" JSONB,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "RendezVousTransitionLog_pkey" PRIMARY KEY ("id")
);
CREATE INDEX "RendezVousTransitionLog_rendezVousId_createdAt_idx" ON "RendezVousTransitionLog"("rendezVousId", "createdAt");
CREATE INDEX "RendezVousTransitionLog_actorUserId_idx" ON "RendezVousTransitionLog"("actorUserId");

CREATE TABLE "Consultation" (
    "id" SERIAL NOT NULL,
    "rendezVousId" INTEGER,
    "patientId" INTEGER NOT NULL,
    "medecinId" INTEGER NOT NULL,
    "date" TIMESTAMP(3) NOT NULL,
    "heure" TEXT NOT NULL,
    "type" TEXT NOT NULL,
    "statut" "StatutConsultation" NOT NULL DEFAULT 'en_attente',
    "constantes" JSONB,
    "diagnostic" TEXT,
    "observations" TEXT,
    "isArchived" BOOLEAN NOT NULL DEFAULT false,
    "archivedAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "Consultation_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "Consultation_rendezVousId_key" ON "Consultation"("rendezVousId");
CREATE INDEX "Consultation_patientId_idx" ON "Consultation"("patientId");
CREATE INDEX "Consultation_medecinId_idx" ON "Consultation"("medecinId");
CREATE INDEX "Consultation_date_idx" ON "Consultation"("date");

CREATE TABLE "ConsultationPresence" (
    "id" SERIAL NOT NULL,
    "consultationId" INTEGER NOT NULL,
    "role" "Role" NOT NULL,
    "userId" INTEGER NOT NULL,
    "lastSeenAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "ConsultationPresence_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "ConsultationPresence_consultationId_role_key" ON "ConsultationPresence"("consultationId", "role");
CREATE INDEX "ConsultationPresence_consultationId_lastSeenAt_idx" ON "ConsultationPresence"("consultationId", "lastSeenAt");
CREATE INDEX "ConsultationPresence_userId_idx" ON "ConsultationPresence"("userId");

CREATE TABLE "Ordonnance" (
    "id" SERIAL NOT NULL,
    "consultationId" INTEGER NOT NULL,
    "patientId" INTEGER NOT NULL,
    "medecinId" INTEGER NOT NULL,
    "contenu" TEXT NOT NULL,
    "date_creation" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "isArchived" BOOLEAN NOT NULL DEFAULT false,
    "archivedAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "Ordonnance_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "Ordonnance_consultationId_key" ON "Ordonnance"("consultationId");

CREATE TABLE "Medicament" (
    "id" SERIAL NOT NULL,
    "nom" TEXT NOT NULL,
    "forme" TEXT NOT NULL,
    "dosage" TEXT NOT NULL,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "Medicament_pkey" PRIMARY KEY ("id")
);

CREATE TABLE "MedicamentOnOrdonnance" (
    "ordonnanceId" INTEGER NOT NULL,
    "medicamentId" INTEGER NOT NULL,
    "posologie" TEXT NOT NULL,
    "duree" TEXT NOT NULL,
    "quantite" INTEGER NOT NULL DEFAULT 1,
    CONSTRAINT "MedicamentOnOrdonnance_pkey" PRIMARY KEY ("ordonnanceId", "medicamentId")
);

CREATE TABLE "Paiement" (
    "id" SERIAL NOT NULL,
    "patientId" INTEGER NOT NULL,
    "rendezVousId" INTEGER NOT NULL,
    "montant" DOUBLE PRECISION NOT NULL,
    "methode" TEXT NOT NULL,
    "statut" "StatutPaiement" NOT NULL DEFAULT 'en_attente',
    "transactionId" TEXT,
    "date_paiement" TIMESTAMP(3),
    "isArchived" BOOLEAN NOT NULL DEFAULT false,
    "archivedAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "Paiement_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "Paiement_rendezVousId_key" ON "Paiement"("rendezVousId");

CREATE TABLE "Prestation" (
    "id" SERIAL NOT NULL,
    "consultationId" INTEGER,
    "patientId" INTEGER NOT NULL,
    "type" TEXT NOT NULL,
    "statut" "StatutPrestation" NOT NULL DEFAULT 'en_attente',
    "resultat" TEXT,
    "date_realisation" TIMESTAMP(3),
    "isArchived" BOOLEAN NOT NULL DEFAULT false,
    "archivedAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "Prestation_pkey" PRIMARY KEY ("id")
);
CREATE INDEX "Prestation_patientId_idx" ON "Prestation"("patientId");
CREATE INDEX "Prestation_consultationId_idx" ON "Prestation"("consultationId");

CREATE TABLE "CreneauDisponible" (
    "id" SERIAL NOT NULL,
    "medecinId" INTEGER NOT NULL,
    "jour" INTEGER NOT NULL,
    "heure" TEXT NOT NULL,
    "actif" BOOLEAN NOT NULL DEFAULT true,
    CONSTRAINT "CreneauDisponible_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "CreneauDisponible_medecinId_jour_heure_key" ON "CreneauDisponible"("medecinId", "jour", "heure");

CREATE TABLE "Notification" (
    "id" SERIAL NOT NULL,
    "userId" INTEGER NOT NULL,
    "titre" TEXT NOT NULL,
    "message" TEXT NOT NULL,
    "lu" BOOLEAN NOT NULL DEFAULT false,
    "isArchived" BOOLEAN NOT NULL DEFAULT false,
    "archivedAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "Notification_pkey" PRIMARY KEY ("id")
);
CREATE INDEX "Notification_userId_idx" ON "Notification"("userId");

CREATE TABLE "ChatThread" (
    "id" SERIAL NOT NULL,
    "participantAUserId" INTEGER NOT NULL,
    "participantBUserId" INTEGER NOT NULL,
    "lastMessageAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "ChatThread_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "ChatThread_participantAUserId_participantBUserId_key" ON "ChatThread"("participantAUserId", "participantBUserId");
CREATE INDEX "ChatThread_participantAUserId_idx" ON "ChatThread"("participantAUserId");
CREATE INDEX "ChatThread_participantBUserId_idx" ON "ChatThread"("participantBUserId");
CREATE INDEX "ChatThread_lastMessageAt_idx" ON "ChatThread"("lastMessageAt");

CREATE TABLE "ChatMessage" (
    "id" SERIAL NOT NULL,
    "threadId" INTEGER NOT NULL,
    "senderUserId" INTEGER NOT NULL,
    "content" TEXT NOT NULL,
    "readAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "ChatMessage_pkey" PRIMARY KEY ("id")
);
CREATE INDEX "ChatMessage_threadId_createdAt_idx" ON "ChatMessage"("threadId", "createdAt");
CREATE INDEX "ChatMessage_senderUserId_idx" ON "ChatMessage"("senderUserId");
CREATE INDEX "ChatMessage_readAt_idx" ON "ChatMessage"("readAt");

CREATE TABLE "PatientTriageEvaluation" (
    "id" SERIAL NOT NULL,
    "patientId" INTEGER NOT NULL,
    "responses" JSONB NOT NULL,
    "niveau" TEXT NOT NULL,
    "urgent" BOOLEAN NOT NULL DEFAULT false,
    "specialiteConseillee" TEXT,
    "recommandations" JSONB NOT NULL,
    "redFlags" JSONB NOT NULL,
    "needsHumanReview" BOOLEAN NOT NULL DEFAULT false,
    "orientation" TEXT NOT NULL,
    "aiModel" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "PatientTriageEvaluation_pkey" PRIMARY KEY ("id")
);
CREATE INDEX "PatientTriageEvaluation_patientId_createdAt_idx" ON "PatientTriageEvaluation"("patientId", "createdAt");

CREATE TABLE "AppSetting" (
    "id" SERIAL NOT NULL,
    "key" TEXT NOT NULL,
    "value" JSONB NOT NULL,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "AppSetting_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "AppSetting_key_key" ON "AppSetting"("key");

CREATE TABLE "UserSetting" (
    "id" SERIAL NOT NULL,
    "userId" INTEGER NOT NULL,
    "value" JSONB NOT NULL,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,
    CONSTRAINT "UserSetting_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX "UserSetting_userId_key" ON "UserSetting"("userId");

-- ==================== CLÉS ÉTRANGÈRES ====================
ALTER TABLE "Patient" ADD CONSTRAINT "Patient_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "Medecin" ADD CONSTRAINT "Medecin_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "Secretaire" ADD CONSTRAINT "Secretaire_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "Secretaire" ADD CONSTRAINT "Secretaire_medecinId_fkey" FOREIGN KEY ("medecinId") REFERENCES "Medecin"("id") ON DELETE SET NULL ON UPDATE CASCADE;
ALTER TABLE "RendezVous" ADD CONSTRAINT "RendezVous_patientId_fkey" FOREIGN KEY ("patientId") REFERENCES "Patient"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "RendezVous" ADD CONSTRAINT "RendezVous_medecinId_fkey" FOREIGN KEY ("medecinId") REFERENCES "Medecin"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "RendezVousTransitionLog" ADD CONSTRAINT "RendezVousTransitionLog_rendezVousId_fkey" FOREIGN KEY ("rendezVousId") REFERENCES "RendezVous"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "Consultation" ADD CONSTRAINT "Consultation_patientId_fkey" FOREIGN KEY ("patientId") REFERENCES "Patient"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "Consultation" ADD CONSTRAINT "Consultation_medecinId_fkey" FOREIGN KEY ("medecinId") REFERENCES "Medecin"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "Consultation" ADD CONSTRAINT "Consultation_rendezVousId_fkey" FOREIGN KEY ("rendezVousId") REFERENCES "RendezVous"("id") ON DELETE SET NULL ON UPDATE CASCADE;
ALTER TABLE "ConsultationPresence" ADD CONSTRAINT "ConsultationPresence_consultationId_fkey" FOREIGN KEY ("consultationId") REFERENCES "Consultation"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "Ordonnance" ADD CONSTRAINT "Ordonnance_consultationId_fkey" FOREIGN KEY ("consultationId") REFERENCES "Consultation"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "Ordonnance" ADD CONSTRAINT "Ordonnance_patientId_fkey" FOREIGN KEY ("patientId") REFERENCES "Patient"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "Ordonnance" ADD CONSTRAINT "Ordonnance_medecinId_fkey" FOREIGN KEY ("medecinId") REFERENCES "Medecin"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "MedicamentOnOrdonnance" ADD CONSTRAINT "MedicamentOnOrdonnance_ordonnanceId_fkey" FOREIGN KEY ("ordonnanceId") REFERENCES "Ordonnance"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "MedicamentOnOrdonnance" ADD CONSTRAINT "MedicamentOnOrdonnance_medicamentId_fkey" FOREIGN KEY ("medicamentId") REFERENCES "Medicament"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "Paiement" ADD CONSTRAINT "Paiement_patientId_fkey" FOREIGN KEY ("patientId") REFERENCES "Patient"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "Paiement" ADD CONSTRAINT "Paiement_rendezVousId_fkey" FOREIGN KEY ("rendezVousId") REFERENCES "RendezVous"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "Prestation" ADD CONSTRAINT "Prestation_consultationId_fkey" FOREIGN KEY ("consultationId") REFERENCES "Consultation"("id") ON DELETE SET NULL ON UPDATE CASCADE;
ALTER TABLE "Prestation" ADD CONSTRAINT "Prestation_patientId_fkey" FOREIGN KEY ("patientId") REFERENCES "Patient"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "CreneauDisponible" ADD CONSTRAINT "CreneauDisponible_medecinId_fkey" FOREIGN KEY ("medecinId") REFERENCES "Medecin"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "Notification" ADD CONSTRAINT "Notification_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "ChatThread" ADD CONSTRAINT "ChatThread_participantAUserId_fkey" FOREIGN KEY ("participantAUserId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "ChatThread" ADD CONSTRAINT "ChatThread_participantBUserId_fkey" FOREIGN KEY ("participantBUserId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "ChatMessage" ADD CONSTRAINT "ChatMessage_threadId_fkey" FOREIGN KEY ("threadId") REFERENCES "ChatThread"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "ChatMessage" ADD CONSTRAINT "ChatMessage_senderUserId_fkey" FOREIGN KEY ("senderUserId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "PatientTriageEvaluation" ADD CONSTRAINT "PatientTriageEvaluation_patientId_fkey" FOREIGN KEY ("patientId") REFERENCES "Patient"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "UserSetting" ADD CONSTRAINT "UserSetting_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
