package com.web.automation.droplink_web.constants;

/**
 * Test ids of Droplink, in one place. Every {@code @TestInfo(id = ...)} of this app points at a constant here, so an id
 * is changed once and every test and report follows.
 *
 * <p>Format {@code DRP-WEB-<MODULE>-<TYPE>-<NNN>}: NNN starts with 0 for a positive test and 1 for a negative test, the
 * last two digits are the sequence inside the module. An id is permanent and a retired number is never reused.</p>
 */
public final class DroplinkTestIds {

    private DroplinkTestIds() {
    }

    // Protocol (API)
    public static final String PRO_AP_001 = "DRP-WEB-PRO-AP-001"; // ProtocolApiTest#createAnswersWithCodeAndToken
    public static final String PRO_AP_101 = "DRP-WEB-PRO-AP-101"; // ProtocolApiNegativeTest#brokenMessagesAreRefused
    public static final String PRO_AP_102 = "DRP-WEB-PRO-AP-102"; // ProtocolApiNegativeTest#wrongVersionAndWrongStepAreRefused
    public static final String PRO_AP_103 = "DRP-WEB-PRO-AP-103"; // ProtocolApiNegativeTest#tooLargeMessageClosesTheConnection

    // Origin and client address (API)
    public static final String ORG_AP_001 = "DRP-WEB-ORG-AP-001"; // OriginApiTest#ourSiteMayConnect
    public static final String ORG_AP_101 = "DRP-WEB-ORG-AP-101"; // OriginApiNegativeTest#otherSitesMayNotConnect
    public static final String ORG_AP_102 = "DRP-WEB-ORG-AP-102"; // OriginApiNegativeTest#brokenClientAddressIsRefused
    public static final String ORG_AP_103 = "DRP-WEB-ORG-AP-103"; // OriginApiNegativeTest#forgedClientAddressIsRefusedLive

    // Pairing (API)
    public static final String PAR_AP_101 = "DRP-WEB-PAR-AP-101"; // PairingApiNegativeTest#staleRequestCannotBeApproved
    public static final String PAR_AP_102 = "DRP-WEB-PAR-AP-102"; // PairingApiNegativeTest#deadCodesGiveOneAnswer
    public static final String PAR_AP_103 = "DRP-WEB-PAR-AP-103"; // PairingApiNegativeTest#thirdDeviceIsTurnedAway

    // Rejoin after a lost connection (API)
    public static final String RJN_AP_001 = "DRP-WEB-RJN-AP-001"; // RejoinApiTest#rejoinGivesANewToken
    public static final String RJN_AP_002 = "DRP-WEB-RJN-AP-002"; // RejoinApiTest#lostReplyLocksNobodyOut
    public static final String RJN_AP_101 = "DRP-WEB-RJN-AP-101"; // RejoinApiNegativeTest#spentOrUnknownTokenFails

    // Limits per client address (API)
    public static final String LIM_AP_101 = "DRP-WEB-LIM-AP-101"; // LimitsApiNegativeTest#tooManyJoinsAreRefused
    public static final String LIM_AP_102 = "DRP-WEB-LIM-AP-102"; // LimitsApiNegativeTest#tooManyNewRoomsAreRefused
    public static final String LIM_AP_103 = "DRP-WEB-LIM-AP-103"; // LimitsApiNegativeTest#tooManyConnectionsAreRefused
    public static final String LIM_AP_104 = "DRP-WEB-LIM-AP-104"; // LimitsApiNegativeTest#forwardedForHeaderChangesNothing

    // Health (API)
    public static final String HLT_AP_001 = "DRP-WEB-HLT-AP-001"; // HealthApiTest#healthSaysOnlyOk
    public static final String HLT_AP_101 = "DRP-WEB-HLT-AP-101"; // HealthApiNegativeTest#onlyGetIsAnswered

    // Server log (API)
    public static final String LOG_AP_101 = "DRP-WEB-LOG-AP-101"; // ServerLogApiNegativeTest#logKeepsSecretsOut

    // Home (UI)
    public static final String HOM_UI_001 = "DRP-WEB-HOM-UI-001"; // HomeTest#chosenFileOpensTheInvitation
    public static final String HOM_UI_002 = "DRP-WEB-HOM-UI-002"; // HomeTest#invitesWithoutAFile
    public static final String HOM_UI_003 = "DRP-WEB-HOM-UI-003"; // HomeTest#sameFileCanBeChosenTwice
    public static final String HOM_UI_004 = "DRP-WEB-HOM-UI-004"; // HomeTest#droppedFileOpensTheInvitation
    public static final String HOM_UI_005 = "DRP-WEB-HOM-UI-005"; // HomeTest#largestFileIsAllowed
    public static final String HOM_UI_006 = "DRP-WEB-HOM-UI-006"; // HomeTest#oddNamesAreShownSafely
    public static final String HOM_UI_101 = "DRP-WEB-HOM-UI-101"; // HomeNegativeTest#emptyFileIsRefused
    public static final String HOM_UI_102 = "DRP-WEB-HOM-UI-102"; // HomeNegativeTest#oneByteTooManyIsRefused
    public static final String HOM_UI_103 = "DRP-WEB-HOM-UI-103"; // HomeNegativeTest#twoFilesAtOnceAreRefused
    public static final String HOM_UI_104 = "DRP-WEB-HOM-UI-104"; // HomeNegativeTest#draggedTextIsIgnored

    // Invite (UI)
    public static final String INV_UI_001 = "DRP-WEB-INV-UI-001"; // InviteTest#linkAndCodeBelongTogether
    public static final String INV_UI_002 = "DRP-WEB-INV-UI-002"; // InviteTest#copyingIsConfirmed
    public static final String INV_UI_003 = "DRP-WEB-INV-UI-003"; // InviteTest#qrCodeHoldsTheLink
    public static final String INV_UI_004 = "DRP-WEB-INV-UI-004"; // InviteTest#countdownRuns
    public static final String INV_UI_005 = "DRP-WEB-INV-UI-005"; // InviteTest#shareMenuGetsTheLink
    public static final String INV_UI_101 = "DRP-WEB-INV-UI-101"; // InviteNegativeTest#refusedCopyIsExplained
    public static final String INV_UI_102 = "DRP-WEB-INV-UI-102"; // InviteNegativeTest#reloadEndsTheInvitation
    public static final String INV_UI_103 = "DRP-WEB-INV-UI-103"; // InviteNegativeTest#openedLinkDoesNothingByItself
    public static final String INV_UI_104 = "DRP-WEB-INV-UI-104"; // InviteNegativeTest#cancelledInvitationIsDead

    // Join (UI)
    public static final String JON_UI_001 = "DRP-WEB-JON-UI-001"; // JoinTest#bothSeeTheSameNumber
    public static final String JON_UI_002 = "DRP-WEB-JON-UI-002"; // JoinTest#typedCodeIsForgiving
    public static final String JON_UI_003 = "DRP-WEB-JON-UI-003"; // JoinTest#pastedLinkGivesACheckedLine
    public static final String JON_UI_004 = "DRP-WEB-JON-UI-004"; // JoinTest#notNowForgetsTheInvitation
    public static final String JON_UI_005 = "DRP-WEB-JON-UI-005"; // JoinTest#linkOpenedInTheSameTabIsRead
    public static final String JON_UI_006 = "DRP-WEB-JON-UI-006"; // JoinTest#joinerCanWalkAwayAndComeBack
    public static final String JON_UI_101 = "DRP-WEB-JON-UI-101"; // JoinNegativeTest#textThatIsNoCodeIsRefused
    public static final String JON_UI_102 = "DRP-WEB-JON-UI-102"; // JoinNegativeTest#deadCodesLookAlike
    public static final String JON_UI_103 = "DRP-WEB-JON-UI-103"; // JoinNegativeTest#damagedLinkWarns
    public static final String JON_UI_104 = "DRP-WEB-JON-UI-104"; // JoinNegativeTest#secondPersonIsTurnedAway

    // Approval (UI)
    public static final String APR_UI_001 = "DRP-WEB-APR-UI-001"; // ApprovalTest#approvingConnectsBoth
    public static final String APR_UI_101 = "DRP-WEB-APR-UI-101"; // ApprovalNegativeTest#refusedJoinerStaysOut
    public static final String APR_UI_102 = "DRP-WEB-APR-UI-102"; // ApprovalNegativeTest#rightPersonGetsInAfterAWrongOne
    public static final String APR_UI_103 = "DRP-WEB-APR-UI-103"; // ApprovalNegativeTest#threeRefusalsCloseTheInvitation

    // Line (UI)
    public static final String LIN_UI_001 = "DRP-WEB-LIN-UI-001"; // LineTest#linkGivesACheckedLine
    public static final String LIN_UI_002 = "DRP-WEB-LIN-UI-002"; // LineTest#typedCodeSaysNotChecked
    public static final String LIN_UI_003 = "DRP-WEB-LIN-UI-003"; // LineTest#lineExplainsItself
    public static final String LIN_UI_101 = "DRP-WEB-LIN-UI-101"; // LineNegativeTest#wrongSecretStopsEverything

    // Theme (UI)
    public static final String THM_UI_001 = "DRP-WEB-THM-UI-001"; // ThemeTest#buttonSwitchesTheTheme
    public static final String THM_UI_002 = "DRP-WEB-THM-UI-002"; // ThemeTest#choiceSurvivesAReload
    public static final String THM_UI_003 = "DRP-WEB-THM-UI-003"; // ThemeTest#pageFollowsTheDeviceAgain
    public static final String THM_UI_101 = "DRP-WEB-THM-UI-101"; // ThemeNegativeTest#buttonWorksWithoutStorage

    // Content (UI)
    public static final String CNT_UI_001 = "DRP-WEB-CNT-UI-001"; // ContentTest#menuScrollsToEverySection
    public static final String CNT_UI_002 = "DRP-WEB-CNT-UI-002"; // ContentTest#questionsOpenInPlace
    public static final String CNT_UI_003 = "DRP-WEB-CNT-UI-003"; // ContentTest#sessionShowsOnlyTheSession
    public static final String CNT_UI_004 = "DRP-WEB-CNT-UI-004"; // ContentTest#outsideLinksAreSafe
    public static final String CNT_UI_101 = "DRP-WEB-CNT-UI-101"; // ContentNegativeTest#noPrivateContactDetails

    // Security (UI and API)
    public static final String SEC_AP_001 = "DRP-WEB-SEC-AP-001"; // SecurityApiTest#securityHeadersAreSent
    public static final String SEC_UI_002 = "DRP-WEB-SEC-UI-002"; // SecurityTest#serverLearnsNeitherSecretNorFile
    public static final String SEC_UI_003 = "DRP-WEB-SEC-UI-003"; // SecurityTest#sessionContactsOnlyOurServer
    public static final String SEC_UI_004 = "DRP-WEB-SEC-UI-004"; // SecurityTest#nothingIsKeptInTheBrowser
    public static final String SEC_UI_005 = "DRP-WEB-SEC-UI-005"; // SecurityTest#publicCodeHoldsNoSurprises
    public static final String SEC_UI_006 = "DRP-WEB-SEC-UI-006"; // SecurityTest#homeContactsOnlyTheSite
    public static final String SEC_UI_101 = "DRP-WEB-SEC-UI-101"; // SecurityNegativeTest#attackPageIsGreen
}
