package com.canopyio.ui

import com.canopyio.AccountProfile
import com.canopyio.DirectAuthConfig
import com.canopyio.SignupAnswer
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the security settings and the profile draw, state by state, read from the `ScreenContent`
 * the account form's describer makes.
 */
class AccountScreensTest {
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun said(key: AccountWordingKey, vararg values: String): String =
        AccountFixtures.said(key, *values)

    private fun screens(
        config: DirectAuthConfig,
        fields: FormFields = FormFields(),
        activity: FormAction? = null,
        passkeys: Boolean = true,
        returnUrl: Boolean = true,
    ): AccountScreens =
        AccountScreens(
            config = config,
            words = AccountFixtures.words,
            fields = fields,
            activity = activity?.let { Activity(it) },
            platform = FormPlatform(passkeys = passkeys, webAuthn = true),
            hasReturnUrl = returnUrl,
            timeZone = utc,
        )

    private fun draw(
        state: AccountState,
        config: DirectAuthConfig = AccountFixtures.config(),
        fields: FormFields? = null,
        activity: FormAction? = null,
        passkeys: Boolean = true,
        returnUrl: Boolean = true,
    ): ScreenContent {
        val page = state.page
        val typed =
            fields
                ?: if (page is AccountPage.Profile) {
                    ProfileForm(config, AccountFixtures.words, page.page.profile).fields
                } else {
                    FormFields()
                }

        return screens(config, typed, activity, passkeys, returnUrl).describe(state)
    }

    private fun security(data: AccountOverview, activity: FormAction? = null): ScreenContent =
        draw(AccountState(AccountPage.Security(data)), activity = activity)

    private fun field(content: ScreenContent, key: FieldKey): SignupFieldBlock? {
        for (block in content.blocks) {
            when (block) {
                is Block.SignupField ->
                    if (block.field.key == key) {
                        return block.field
                    }
                is Block.Pair -> {
                    if (block.start.key == key) {
                        return block.start
                    }

                    if (block.end.key == key) {
                        return block.end
                    }
                }
                else -> Unit
            }
        }

        return null
    }

    private fun run(text: String, bold: Boolean = false) = NoteRun(text, bold)

    private fun menu(title: String, label: String, action: FormAction, acts: Boolean = false) =
        RowAction.Menu(
            said(AccountWordingKey.TWO_STEP_ACTIONS, title),
            listOf(MenuItem(label, action, acts = acts, danger = true)),
        )

    private fun deviceName(browser: String, system: String) =
        said(AccountWordingKey.DEVICE_NAME, browser, system)

    // The security settings

    @Test
    fun theSecuritySettingsHaveTheHeadingTheTabsAndTheWideColumn() {
        val content = security(AccountFixtures.plain())

        assertEquals(said(AccountWordingKey.TITLE), content.heading)
        assertEquals(said(AccountWordingKey.SUBTITLE), content.subtitle)
        assertTrue(content.wide)
        assertTrue(content.sectionsOnCard)
        assertNull(content.back)
        assertEquals(
            TabsBlock(
                listOf(
                    TabsBlock.Tab(
                        said(AccountWordingKey.TABS_SECURITY),
                        FormIcon.SHIELD,
                        true,
                        FormAction.ShowAccountTab(CanopyAccountStart.SECURITY),
                    ),
                    TabsBlock.Tab(
                        said(AccountWordingKey.TABS_PROFILE),
                        FormIcon.USER,
                        false,
                        FormAction.ShowAccountTab(CanopyAccountStart.PROFILE),
                    ),
                ),
                said(AccountWordingKey.TABS_LABEL),
            ),
            content.tabs,
        )
    }

    @Test
    fun aMessageSitsInTheAlertSlotAboveTheSections() {
        val alert = FormMessage(FormMessage.Tone.ERROR, "R(server_error)")
        val content = draw(AccountState(AccountPage.Security(AccountFixtures.plain()), alert))

        assertEquals(alert, content.alert)
    }

    @Test
    fun howYouSignInHasTheAddressThePasswordAndAddingAPasskey() {
        val section = security(AccountFixtures.plain()).sectionBlocks.first()

        assertEquals(said(AccountWordingKey.SIGN_IN_SECTION_TITLE), section.title)
        assertEquals(said(AccountWordingKey.SIGN_IN_SECTION_DETAIL), section.detail)
        assertEquals(FormIcon.LOCK, section.icon)
        assertEquals(
            listOf(
                ListRow(
                    mark = RowMark.Icon(FormIcon.MAIL),
                    title = said(AccountWordingKey.SIGN_IN_EMAIL_LABEL),
                    detail = AccountFixtures.EMAIL,
                    action =
                        RowAction.Button(
                            said(AccountWordingKey.SIGN_IN_CHANGE),
                            FormAction.OpenChange(AccountChange.ChangeEmail),
                        ),
                ),
                ListRow(
                    mark = RowMark.Icon(FormIcon.LOCK),
                    title = said(AccountWordingKey.SIGN_IN_PASSWORD_LABEL),
                    detail = said(AccountWordingKey.PASSWORD_SET),
                    action =
                        RowAction.Button(
                            said(AccountWordingKey.SIGN_IN_CHANGE),
                            FormAction.OpenChange(AccountChange.Password),
                        ),
                ),
                ListRow(
                    mark = RowMark.Icon(FormIcon.KEY),
                    title = said(AccountWordingKey.SIGN_IN_PASSKEY_LABEL),
                    detail = said(AccountWordingKey.SIGN_IN_PASSKEY_ADD_DETAIL),
                    action =
                        RowAction.Button(
                            said(AccountWordingKey.SIGN_IN_PASSKEY_ADD_LINK),
                            FormAction.OpenChange(AccountChange.AddSignInPasskey),
                        ),
                ),
            ),
            section.rows?.rows,
        )
        assertNull(section.rows?.footer)
    }

    @Test
    fun addingASignInPasskeyIsAbsentOnADeviceWithoutPasskeys() {
        val content =
            draw(AccountState(AccountPage.Security(AccountFixtures.plain())), passkeys = false)

        assertEquals(
            listOf(
                said(AccountWordingKey.SIGN_IN_EMAIL_LABEL),
                said(AccountWordingKey.SIGN_IN_PASSWORD_LABEL),
            ),
            content.sectionBlocks.first().rows?.rows?.map { it.title },
        )
    }

    @Test
    fun anEnvironmentWithNoPasskeysForThisAppOffersNoPasskeyOrKeyAnywhere() {
        val config = AccountFixtures.config(mapOf("native_passkeys_available" to false))
        val screens =
            AccountScreens(
                config = config,
                words = AccountFixtures.words,
                fields = FormFields(),
                platform = FormPlatform(passkeys = true, webAuthn = true),
                hasReturnUrl = true,
                timeZone = utc,
                data = AccountFixtures.held(listOf("webauthn", "totp")),
            )
        val content = screens.describe(AccountState(AccountPage.Security(AccountFixtures.full())))

        assertFalse(content.toString().contains("AddSignInPasskey"))

        val stepUp =
            screens.describe(AccountState(AccountPage.StepUp(StepUpPage(AccountPurpose.Add))))

        assertFalse(stepUp.toString().contains("ProveWithPasskey"))
        assertNotNull(stepUp.textField(FieldKey.CODE))

        for (passkey in listOf(true, false)) {
            val adding = screens.describe(AccountState(AccountPage.AddWebAuthn(passkey)))

            assertTrue("$passkey", adding.textFields.isEmpty())
            assertFalse("$passkey", adding.buttons.any { it.action is FormAction.AddKey })
        }
    }

    @Test
    fun anAddressManagedElsewhereHasNoChangeAndAPasswordToSetSaysHow() {
        val data =
            AccountFixtures.plain()
                .copy(
                    security =
                        AccountFixtures.security(
                            mapOf(
                                "can_add_second_factor" to false,
                                "can_add_sign_in_passkey" to false,
                                "can_change_password" to false,
                                "can_set_password" to true,
                                "can_change_email" to false,
                            )
                        )
                )

        assertEquals(
            listOf(
                ListRow(
                    mark = RowMark.Icon(FormIcon.MAIL),
                    title = said(AccountWordingKey.SIGN_IN_EMAIL_LABEL),
                    detail =
                        "${AccountFixtures.EMAIL} · ${said(AccountWordingKey.SIGN_IN_EMAIL_MANAGED)}",
                ),
                ListRow(
                    mark = RowMark.Icon(FormIcon.LOCK),
                    title = said(AccountWordingKey.SIGN_IN_PASSWORD_LABEL),
                    detail =
                        "${said(AccountWordingKey.PASSWORD_NOT_SET)} · " +
                            said(AccountWordingKey.SIGN_IN_NOT_SET_DETAIL),
                    action =
                        RowAction.Button(
                            said(AccountWordingKey.PASSWORD_SET_LINK),
                            FormAction.OpenChange(AccountChange.Password),
                        ),
                ),
            ),
            security(data).sectionBlocks.first().rows?.rows,
        )
    }

    @Test
    fun aPasswordThePersonMayNeitherChangeNorSetHasNoRow() {
        val data =
            AccountFixtures.plain()
                .copy(
                    security =
                        AccountFixtures.security(
                            mapOf(
                                "can_change_password" to false,
                                "can_add_sign_in_passkey" to false,
                            )
                        )
                )

        assertEquals(
            listOf(said(AccountWordingKey.SIGN_IN_EMAIL_LABEL)),
            security(data).sectionBlocks.first().rows?.rows?.map { it.title },
        )
    }

    @Test
    fun signInPasskeysLinkedAccountsAndProvidersToLinkEachHaveARow() {
        val rows = security(AccountFixtures.full()).sectionBlocks.first().rows!!.rows

        assertEquals(6, rows.size)
        assertEquals(
            ListRow(
                mark = RowMark.Icon(FormIcon.KEY),
                title = "MacBook Touch ID",
                detail =
                    "${said(AccountWordingKey.SIGN_IN_PASSKEY_LABEL)} · " +
                        said(AccountWordingKey.FACTORS_LAST_USED, "Nov 2, 2026"),
                action =
                    menu(
                        "MacBook Touch ID",
                        said(AccountWordingKey.FACTORS_REMOVE_LINK),
                        FormAction.OpenChange(AccountChange.RemoveFactor("f1")),
                    ),
            ),
            rows[2],
        )
        assertEquals(said(AccountWordingKey.SIGN_IN_PASSKEY_LABEL), rows[3].title)
        assertEquals(
            ListRow(
                mark = RowMark.Provider(ProviderMark.GOOGLE),
                title = "Google",
                detail =
                    "${AccountFixtures.EMAIL} · " +
                        said(AccountWordingKey.LINKED_ACCOUNTS_LINKED_ON, "Mar 14, 2026"),
                action =
                    menu(
                        "Google",
                        said(AccountWordingKey.LINKED_ACCOUNTS_UNLINK_LINK),
                        FormAction.OpenChange(AccountChange.Unlink("l1")),
                    ),
            ),
            rows[4],
        )
        assertEquals(
            ListRow(
                mark = RowMark.Provider(ProviderMark.GITHUB),
                title = "GitHub",
                detail = said(AccountWordingKey.LINKED_ACCOUNTS_NOT_LINKED),
                action =
                    RowAction.Button(
                        said(AccountWordingKey.LINKED_ACCOUNTS_LINK_LINK),
                        FormAction.OpenChange(AccountChange.Link("github")),
                    ),
            ),
            rows[5],
        )
    }

    @Test
    fun withNoReturnAddressNoProviderIsOfferedToLink() {
        val content =
            draw(AccountState(AccountPage.Security(AccountFixtures.full())), returnUrl = false)
        val rows = content.sectionBlocks.first().rows!!.rows

        assertFalse(rows.any { it.title == "GitHub" })
        assertTrue(rows.any { it.title == "Google" })
    }

    @Test
    fun aProviderOfAKindCanopyHasNoMarkForWearsTheGenericOne() {
        assertEquals(ProviderMark.GOOGLE, AccountScreens.mark("google"))
        assertEquals(ProviderMark.GENERIC, AccountScreens.mark("oidc"))
        assertEquals(ProviderMark.GENERIC, AccountScreens.mark("passkey"))
    }

    @Test
    fun twoStepOffHasTheWarningBadgeAndTheFirstMethodToSetUp() {
        val section = security(AccountFixtures.plain()).sectionBlocks[1]

        assertEquals(said(AccountWordingKey.TWO_STEP_SECTION_TITLE), section.title)
        assertEquals(said(AccountWordingKey.TWO_STEP_OFF_DETAIL), section.detail)
        assertEquals(
            BadgeBlock(said(AccountWordingKey.TWO_STEP_STATE_OFF), BadgeBlock.Tone.WARNING),
            section.badge,
        )
        assertEquals(
            listOf<Block>(
                Block.EmptyState(
                    EmptyStateBlock(
                        FormIcon.KEY,
                        said(AccountWordingKey.TWO_STEP_EMPTY_TITLE),
                        said(AccountWordingKey.TWO_STEP_EMPTY_DETAIL),
                        SectionButton(
                            said(AccountWordingKey.TWO_STEP_SET_UP_FIRST),
                            FormAction.OpenChange(AccountChange.AddSecondFactor),
                            SectionButtonStyle.PRIMARY,
                            FormIcon.PLUS,
                        ),
                    )
                )
            ),
            section.blocks,
        )
    }

    @Test
    fun twoStepIsLeftOutWhenItIsOffAndCannotBeSetUp() {
        val data =
            AccountFixtures.plain()
                .copy(security = AccountFixtures.security(mapOf("can_add_second_factor" to false)))

        assertEquals(
            listOf(
                said(AccountWordingKey.SIGN_IN_SECTION_TITLE),
                said(AccountWordingKey.SIGNED_IN_SECTION_TITLE),
            ),
            security(data).sectionBlocks.map { it.title },
        )
    }

    @Test
    fun twoStepOnHasEachMethodTheRecoveryCodesAndTheFooter() {
        val section = security(AccountFixtures.full()).sectionBlocks[1]
        val rows = section.rows!!

        assertEquals(said(AccountWordingKey.TWO_STEP_SECTION_DETAIL), section.detail)
        assertEquals(BadgeBlock(said(AccountWordingKey.TWO_STEP_STATE_ON)), section.badge)
        assertEquals(
            listOf(
                ListRow(
                    mark = RowMark.Icon(FormIcon.PHONE),
                    title = "Authenticator",
                    detail =
                        "${said(AccountWordingKey.FACTORS_TYPE_TOTP)} · " +
                            said(AccountWordingKey.FACTORS_LAST_USED, "Nov 2, 2026"),
                    action =
                        menu(
                            "Authenticator",
                            said(AccountWordingKey.FACTORS_REMOVE_LINK),
                            FormAction.OpenChange(AccountChange.RemoveFactor("f2")),
                        ),
                ),
                ListRow(
                    mark = RowMark.Icon(FormIcon.KEY),
                    title = "YubiKey 5C",
                    badges =
                        listOf(
                            BadgeBlock(
                                said(AccountWordingKey.FACTORS_NOT_ALLOWED),
                                BadgeBlock.Tone.WARNING,
                            )
                        ),
                    detail =
                        "${said(AccountWordingKey.FACTORS_TYPE_WEBAUTHN)} · " +
                            said(AccountWordingKey.FACTORS_NEVER_USED),
                    action =
                        menu(
                            "YubiKey 5C",
                            said(AccountWordingKey.FACTORS_REMOVE_LINK),
                            FormAction.OpenChange(AccountChange.RemoveFactor("f3")),
                        ),
                ),
                ListRow(
                    mark = RowMark.Icon(FormIcon.CODES),
                    title = said(AccountWordingKey.TWO_STEP_CODES_TITLE),
                    detail = said(AccountWordingKey.TWO_STEP_CODES_DETAIL, "8"),
                    action =
                        RowAction.Link(
                            said(AccountWordingKey.TWO_STEP_NEW_CODES),
                            FormAction.OpenChange(AccountChange.RegenerateCodes),
                        ),
                ),
            ),
            rows.rows,
        )
        assertEquals(
            RowsFooter(
                listOf(
                    run(said(AccountWordingKey.TWO_STEP_FOOTER_METHODS) + " "),
                    run("2", bold = true),
                    run(" · "),
                    run(said(AccountWordingKey.TWO_STEP_FOOTER_NOT_ALLOWED) + " "),
                    run("1", bold = true),
                ),
                listOf(
                    SectionButton(
                        said(AccountWordingKey.TWO_STEP_ADD_METHOD),
                        FormAction.OpenChange(AccountChange.AddSecondFactor),
                        SectionButtonStyle.SECONDARY,
                        FormIcon.PLUS,
                    )
                ),
            ),
            rows.footer,
        )
    }

    @Test
    fun withEveryMethodAcceptedAndNoneToAddTheFooterHasTheCountAlone() {
        val full = AccountFixtures.full()
        val data =
            full.copy(
                factors = full.factors.filter { it.allowed },
                security =
                    AccountFixtures.security(
                        mapOf(
                            "can_add_second_factor" to false,
                            "recovery_codes_remaining" to 3,
                            "two_step_enabled" to true,
                        )
                    ),
            )
        val rows = security(data).sectionBlocks[1].rows!!

        assertEquals(
            RowsFooter(
                listOf(run(said(AccountWordingKey.TWO_STEP_FOOTER_METHODS) + " "), run("1", true)),
                emptyList(),
            ),
            rows.footer,
        )
        assertEquals(said(AccountWordingKey.TWO_STEP_CODES_DETAIL, "3"), rows.rows.last().detail)
    }

    @Test
    fun thisDeviceAloneHasItsBadgeNoSignOutAndTheCount() {
        val section = security(AccountFixtures.plain()).sectionBlocks.last()
        val rows = section.rows!!

        assertEquals(said(AccountWordingKey.SIGNED_IN_SECTION_TITLE), section.title)
        assertEquals(FormIcon.LAPTOP, section.icon)
        assertEquals(
            listOf(
                ListRow(
                    mark = RowMark.Icon(FormIcon.PHONE),
                    title = deviceName("Safari", "iOS"),
                    badges = listOf(BadgeBlock(said(AccountWordingKey.SESSIONS_THIS_DEVICE))),
                    detail =
                        "${said(AccountWordingKey.SESSIONS_SIGNED_IN, "Nov 2, 2026")} · 203.0.113.7",
                )
            ),
            rows.rows,
        )
        assertEquals(
            RowsFooter(
                listOf(run(said(AccountWordingKey.SESSIONS_FOOTER_COUNT) + " "), run("1", true)),
                listOf(
                    SectionButton(
                        said(AccountWordingKey.SIGNED_IN_SIGN_OUT_EVERYWHERE_ELSE),
                        FormAction.OpenChange(AccountChange.SignOutEverywhere),
                        SectionButtonStyle.DANGER,
                        FormIcon.SIGN_OUT,
                    )
                ),
            ),
            rows.footer,
        )
    }

    @Test
    fun otherSessionsAreNamedForTheirDeviceEachWithSignOutInAMenu() {
        val rows =
            security(AccountFixtures.full())
                .sectionBlocks
                .first { it.title == said(AccountWordingKey.SIGNED_IN_SECTION_TITLE) }
                .rows!!

        assertEquals(
            listOf(
                deviceName("Safari", "iOS"),
                deviceName("Chrome", "macOS"),
                deviceName("Firefox", "Windows"),
                said(AccountWordingKey.SESSIONS_UNKNOWN_DEVICE),
            ),
            rows.rows.map { it.title },
        )
        assertEquals(
            listOf(
                RowMark.Icon(FormIcon.PHONE),
                RowMark.Icon(FormIcon.LAPTOP),
                RowMark.Icon(FormIcon.LAPTOP),
                RowMark.Icon(FormIcon.QUESTION),
            ),
            rows.rows.map { it.mark },
        )
        assertEquals(said(AccountWordingKey.SESSIONS_SIGNED_IN, "Nov 2, 2026"), rows.rows[2].detail)
        assertEquals(
            menu(
                deviceName("Chrome", "macOS"),
                said(AccountWordingKey.SESSIONS_SIGN_OUT_LINK),
                FormAction.SignOutSession("s2"),
                acts = true,
            ),
            rows.rows[1].action,
        )
        assertEquals(
            listOf(
                run(said(AccountWordingKey.SESSIONS_FOOTER_MORE) + " "),
                run("4", true),
                run(" "),
                run("12", true),
            ),
            rows.footer?.note,
        )
    }

    @Test
    fun everyRowActionThatActsOrRemovesIsAMenu() {
        val rows =
            security(AccountFixtures.full()).sectionBlocks.flatMap { it.rows?.rows.orEmpty() }
        val actions = rows.mapNotNull { it.action }

        assertTrue(actions.any { it is RowAction.Menu })

        for (action in actions) {
            val opens =
                when (action) {
                    is RowAction.Button -> action.action
                    is RowAction.Link -> action.action
                    is RowAction.Menu -> null
                }

            if (opens != null) {
                assertTrue(
                    "$action acts straight from the row",
                    opens is FormAction.OpenChange &&
                        opens.change !is AccountChange.RemoveFactor &&
                        opens.change !is AccountChange.Unlink,
                )
            }
        }
    }

    @Test
    fun whileARequestIsOutEveryMenuActionThatActsIsDisabled() {
        val content = security(AccountFixtures.full(), activity = FormAction.SignOutSession("s2"))
        val items =
            content.sectionBlocks
                .flatMap { it.rows?.rows.orEmpty() }
                .mapNotNull { it.action as? RowAction.Menu }
                .flatMap { it.items }
        val acting = items.filter { it.acts }
        val routing = items.filter { !it.acts }

        assertTrue(acting.isNotEmpty())
        assertTrue(acting.all { it.disabled })
        assertTrue(routing.none { it.disabled })
    }

    @Test
    fun trustedDevicesAreEachNamedWithStopTrustingAndStopTrustingAll() {
        val section = security(AccountFixtures.full()).sectionBlocks.last()
        val rows = section.rows!!
        val chrome = deviceName("Chrome", "macOS")
        val unnamed = said(AccountWordingKey.TRUSTED_DEVICES_UNNAMED_DEVICE)
        val seen = said(AccountWordingKey.TRUSTED_DEVICES_LAST_SEEN, "Nov 20, 2026")

        assertEquals(said(AccountWordingKey.SIGNED_IN_TRUSTED_TITLE), section.title)
        assertEquals(said(AccountWordingKey.SIGNED_IN_TRUSTED_DETAIL), section.detail)
        assertEquals(FormIcon.SHIELD, section.icon)
        assertEquals(
            listOf(
                ListRow(
                    mark = RowMark.Icon(FormIcon.LAPTOP),
                    title = chrome,
                    detail = seen,
                    action =
                        menu(
                            chrome,
                            said(AccountWordingKey.SIGNED_IN_STOP_TRUSTING),
                            FormAction.StopTrustingDevice("d1"),
                            acts = true,
                        ),
                ),
                ListRow(
                    mark = RowMark.Icon(FormIcon.LAPTOP),
                    title = unnamed,
                    detail = seen,
                    action =
                        menu(
                            unnamed,
                            said(AccountWordingKey.SIGNED_IN_STOP_TRUSTING),
                            FormAction.StopTrustingDevice("d2"),
                            acts = true,
                        ),
                ),
            ),
            rows.rows,
        )
        assertEquals(
            RowsFooter(
                listOf(run(said(AccountWordingKey.SIGNED_IN_FOOTER_TRUSTED) + " "), run("2", true)),
                listOf(
                    SectionButton(
                        said(AccountWordingKey.SIGNED_IN_STOP_TRUSTING_ALL),
                        FormAction.OpenChange(AccountChange.StopTrustingDevices),
                        SectionButtonStyle.SECONDARY,
                        FormIcon.SHIELD_OFF,
                    )
                ),
            ),
            rows.footer,
        )
    }

    @Test
    fun withNoTrustedDeviceTheSectionIsLeftOut() {
        assertFalse(
            security(AccountFixtures.plain()).sectionBlocks.any {
                it.title == said(AccountWordingKey.SIGNED_IN_TRUSTED_TITLE)
            }
        )
    }

    @Test
    fun aDeviceIsNamedForItsBrowserOnItsSystemOrTheFallback() {
        val words = AccountFixtures.words

        assertEquals(
            deviceName("Firefox", "Windows"),
            DeviceNames.name(AccountFixtures.WINDOWS_FIREFOX, "?", words),
        )
        assertEquals(
            deviceName("Edge", "Linux"),
            DeviceNames.name(
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/131.0 Safari/537.36 " +
                    "Edg/131.0",
                "?",
                words,
            ),
        )
        assertEquals("?", DeviceNames.name("curl/8.4.0", "?", words))
        assertEquals("Windows", DeviceNames.name("Mozilla/5.0 (Windows NT 10.0)", "?", words))
        assertEquals("?", DeviceNames.name(null, "?", words))
        assertEquals("?", DeviceNames.name("", "?", words))
        assertEquals(FormIcon.PHONE, DeviceNames.icon("Mozilla/5.0 (Linux; Android 14) Mobile"))
        assertEquals(FormIcon.LAPTOP, DeviceNames.icon(AccountFixtures.MAC_CHROME))
        assertEquals(FormIcon.QUESTION, DeviceNames.icon(null))
    }

    // The profile

    private fun ownFields(locked: Set<String> = setOf("employee_id")): DirectAuthConfig =
        AccountFixtures.config(mapOf("signup_fields" to AccountFixtures.profileFields(locked)))

    private fun answered(managed: Boolean = false): AccountProfile =
        AccountFixtures.profile(
            mapOf("profile" to AccountFixtures.answers, "name_managed" to managed)
        )

    private fun typed(firstName: String = "Ada"): FormFields =
        FormFields(
            firstName = firstName,
            lastName = "Lovelace",
            profile = ProfileForm.formValues(answered().profile),
        )

    @Test
    fun theProfileHasTheNamesTheDetailsALockedFieldAndTheSaveBar() {
        val config = ownFields()
        val content =
            draw(AccountState(AccountPage.Profile(ProfilePage(answered()))), config = config)
        val sections = content.sectionBlocks
        val app = config.productDisplayName

        assertEquals(said(AccountWordingKey.TITLE), content.heading)
        assertEquals(listOf(false, true), content.tabs?.tabs?.map { it.current })
        assertFalse(content.sectionsOnCard)
        assertEquals(
            listOf(
                said(AccountWordingKey.PROFILE_SECTION_TITLE),
                said(AccountWordingKey.PROFILE_DETAILS_TITLE),
            ),
            sections.map { it.title },
        )
        assertEquals(listOf(FormIcon.USER, FormIcon.CODES), sections.map { it.icon })
        assertEquals(
            listOf(
                said(AccountWordingKey.PROFILE_SECTION_DETAIL),
                said(AccountWordingKey.PROFILE_DETAILS_DETAIL, app),
            ),
            sections.map { it.detail },
        )
        assertEquals(
            said(AccountWordingKey.PROFILE_FIRST_LABEL),
            field(content, FieldKey.FIRST_NAME)?.label,
        )
        assertEquals(ProfileForm.NAME_MAX_LENGTH, field(content, FieldKey.FIRST_NAME)?.maxLength)
        assertEquals(
            said(AccountWordingKey.PROFILE_LAST_LABEL),
            field(content, FieldKey.LAST_NAME)?.label,
        )

        val locked = field(content, FieldKey.Profile("employee_id"))!!

        assertTrue(locked.readOnly)
        assertEquals("E-1815", locked.shown)
        assertEquals(said(AccountWordingKey.PROFILE_LOCKED, app), locked.locked)
        assertEquals(false, field(content, FieldKey.Profile("company"))?.readOnly)
        assertNull(field(content, FieldKey.Profile("company"))?.locked)
        assertEquals(
            SaveBarBlock(
                SaveBarBlock.State.CLEAN,
                false,
                said(AccountWordingKey.PROFILE_FOOTER_PLAIN),
            ),
            content.saveBar,
        )
        assertNull(content.focus)
    }

    @Test
    fun theProfileShowsOnlyFieldsThePersonCanSeeAndEditsOnlyThoseTheyCanEdit() {
        val fields =
            AccountFixtures.profileFields() +
                listOf(
                    mapOf(
                        "key" to "internal_code",
                        "type" to "short_text",
                        "required" to false,
                        "label" to "Internal",
                        "person_can_see" to false,
                        "person_can_edit" to false,
                    )
                )
        val config = AccountFixtures.config(mapOf("signup_fields" to fields))
        val profile =
            AccountFixtures.profile(
                mapOf("profile" to AccountFixtures.answers + mapOf("internal_code" to "X-1"))
            )
        val content = draw(AccountState(AccountPage.Profile(ProfilePage(profile))), config = config)

        assertNull(field(content, FieldKey.Profile("internal_code")))
        assertFalse(content.toString().contains("X-1"))
        assertTrue(field(content, FieldKey.Profile("employee_id"))!!.readOnly)

        val form = ProfileForm(config, AccountFixtures.words, profile)
        val typed =
            form.fields.copy(
                profile =
                    form.fields.profile +
                        mapOf("employee_id" to "E-1", "internal_code" to "X-2", "company" to "B")
            )

        val sent = form.change(typed)

        assertEquals(SignupAnswer.Text("B"), sent["company"])
        assertFalse(sent.containsKey("employee_id"))
        assertFalse(sent.containsKey("internal_code"))
    }

    @Test
    fun aProfileWithNoFieldsOfItsOwnAsksTheNamesAlone() {
        val content =
            draw(AccountState(AccountPage.Profile(ProfilePage(AccountFixtures.profile()))))

        assertEquals(
            listOf(said(AccountWordingKey.PROFILE_SECTION_TITLE)),
            content.sectionBlocks.map { it.title },
        )
        assertEquals(SaveBarBlock.State.CLEAN, content.saveBar?.state)
    }

    @Test
    fun namesManagedElsewhereAreShownReadOnlyWithWhy() {
        val content =
            draw(
                AccountState(AccountPage.Profile(ProfilePage(answered(managed = true)))),
                config = ownFields(),
            )
        val names = content.sectionBlocks.first()
        val pair = names.blocks.first() as Block.Pair

        assertTrue(pair.start.readOnly && pair.end.readOnly)
        assertEquals("Ada", pair.start.shown)
        assertEquals("Lovelace", pair.end.shown)
        assertEquals(Block.Detail(said(AccountWordingKey.PROFILE_MANAGED)), names.blocks.last())
        assertNotNull(content.saveBar)
    }

    @Test
    fun withNothingThePersonMayChangeThereIsNoSaveBar() {
        val content =
            draw(
                AccountState(AccountPage.Profile(ProfilePage(answered(managed = true)))),
                config =
                    ownFields(
                        setOf("company", "about", "team", "seats", "newsletter", "employee_id")
                    ),
            )

        assertNull(content.saveBar)
        assertEquals(2, content.sectionBlocks.size)
    }

    @Test
    fun editedTheSaveBarCountsTheUnsavedChangesAndOffersDiscardAndSave() {
        val fields = typed("Augusta").let { it.copy(profile = it.profile + ("newsletter" to "")) }
        val content =
            draw(
                AccountState(AccountPage.Profile(ProfilePage(answered(), edited = true))),
                config = ownFields(),
                fields = fields,
            )
        val bar = content.saveBar!!

        assertEquals(SaveBarBlock.State.UNSAVED, bar.state)
        assertEquals(said(AccountWordingKey.PROFILE_FOOTER_UNSAVED, "2"), bar.note)
        assertEquals(said(AccountWordingKey.PROFILE_DISCARD), bar.discard?.label)
        assertEquals(FormAction.DiscardProfile, bar.discard?.action)
        assertEquals(said(AccountWordingKey.PROFILE_SAVE), bar.save?.label)
        assertEquals(FormAction.SaveProfile, bar.save?.action)
        assertFalse(bar.saving)
    }

    @Test
    fun editedBackToWhatIsSavedHasNothingToPress() {
        val content =
            draw(
                AccountState(AccountPage.Profile(ProfilePage(answered(), edited = true))),
                config = ownFields(),
            )

        assertEquals(
            SaveBarBlock(
                SaveBarBlock.State.CLEAN,
                false,
                said(AccountWordingKey.PROFILE_FOOTER_CLEAN),
            ),
            content.saveBar,
        )
    }

    @Test
    fun savingTheSaveBarSaysSoAndSaveSaysItIsSaving() {
        val config = ownFields()
        val content =
            draw(
                AccountState(AccountPage.Profile(ProfilePage(answered(), edited = true))),
                config = config,
                fields = typed("Augusta"),
                activity = FormAction.SaveProfile,
            )

        assertEquals(true, content.saveBar?.saving)
        assertEquals(
            said(AccountWordingKey.PROFILE_SAVING),
            screens(config, activity = FormAction.SaveProfile).busyLabel(FormAction.SaveProfile),
        )
    }

    @Test
    fun justSavedTheSaveBarSaysTheChangesWereSaved() {
        val content =
            draw(
                AccountState(AccountPage.Profile(ProfilePage(answered(), saved = true))),
                config = ownFields(),
            )

        assertEquals(
            SaveBarBlock(
                SaveBarBlock.State.SAVED,
                false,
                said(AccountWordingKey.PROFILE_FOOTER_SAVED),
            ),
            content.saveBar,
        )
    }

    @Test
    fun aSaveRefusedForOneFieldSaysItUnderItWithFocusOnIt() {
        val fields = typed().let { it.copy(profile = it.profile + ("company" to "")) }
        val page =
            ProfilePage(
                answered(),
                problems = listOf(AccountFixtures.problem("company", "required")),
            )
        val content =
            draw(AccountState(AccountPage.Profile(page)), config = ownFields(), fields = fields)
        val bar = content.saveBar!!

        assertNotNull(field(content, FieldKey.Profile("company"))?.error)
        assertEquals(FocusTarget.Field(FieldKey.Profile("company")), content.focus)
        assertEquals(SaveBarBlock.State.REFUSED, bar.state)
        assertEquals(said(AccountWordingKey.PROFILE_FOOTER_REFUSED, "1"), bar.note)
        assertTrue(bar.save != null && bar.discard != null)
        assertFalse(content.blocks.any { it is Block.ErrorSummary })
    }

    @Test
    fun aSaveRefusedForTwoFieldsPutsTheSummaryFirstWithFocusOnIt() {
        val page =
            ProfilePage(
                answered(),
                problems =
                    listOf(
                        AccountFixtures.problem("company", "required"),
                        AccountFixtures.problem("seats", "too_high"),
                    ),
            )
        val content = draw(AccountState(AccountPage.Profile(page)), config = ownFields())
        val summary = content.sections.first().first() as Block.ErrorSummary

        assertEquals(2, summary.summary.items.size)
        assertEquals(FocusTarget.ErrorSummary, content.focus)
        assertEquals(said(AccountWordingKey.PROFILE_FOOTER_REFUSED, "2"), content.saveBar?.note)
    }

    @Test
    fun aRefusalForAFieldThePageDoesNotAskSaysTheFieldsChanged() {
        val page =
            ProfilePage(
                answered(),
                problems = listOf(AccountFixtures.problem("retired", "not_asked")),
            )
        val content = draw(AccountState(AccountPage.Profile(page)), config = ownFields())

        assertEquals(
            FormMessage(FormMessage.Tone.ERROR, said(AccountWordingKey.PROFILE_FIELDS_CHANGED)),
            content.alert,
        )
        assertEquals(SaveBarBlock.State.CLEAN, content.saveBar?.state)
    }

    @Test
    fun aProfileChangedElsewhereSaysSoAboveTheFields() {
        val alert = FormMessage(FormMessage.Tone.ERROR, said(AccountWordingKey.PROFILE_CONFLICT))
        val content =
            draw(
                AccountState(AccountPage.Profile(ProfilePage(answered())), alert),
                config = ownFields(),
            )

        assertEquals(alert, content.alert)
    }

    @Test
    fun aRequiredFieldEmptiedIsMarkedByTheInputChecks() {
        val fields = typed().let { it.copy(profile = it.profile + ("company" to "")) }
        val state =
            AccountState(
                AccountPage.Profile(ProfilePage(answered(), edited = true)),
                invalid =
                    listOf(
                        InvalidInput(
                            FieldKey.Profile("company"),
                            InputProblem.REQUIRED,
                            FormAction.SaveProfile,
                        )
                    ),
            )
        val content = draw(state, config = ownFields(), fields = fields)

        assertNotNull(field(content, FieldKey.Profile("company"))?.error)
        assertNull(field(content, FieldKey.Profile("about"))?.error)
    }

    @Test
    fun theChangeSendsEachFieldThePersonMayChangeByItsType() {
        val form = ProfileForm(ownFields(), AccountFixtures.words, answered())
        val typed =
            form.fields.copy(
                profile =
                    form.fields.profile +
                        mapOf(
                            "company" to "  Babbage & Co  ",
                            "about" to "one\r\ntwo",
                            "seats" to "12",
                            "newsletter" to "",
                            "team" to "",
                        )
            )
        val change = form.change(typed)

        assertEquals(SignupAnswer.Text("Babbage & Co"), change["company"])
        assertEquals(SignupAnswer.Text("one\ntwo"), change["about"])
        assertEquals(SignupAnswer.Number(12.0), change["seats"])
        assertEquals(SignupAnswer.Flag(false), change["newsletter"])
        assertTrue(change.containsKey("team"))
        assertNull(change["team"])
        assertFalse(change.containsKey("employee_id"))
        assertEquals(5, form.changed(typed))

        val words = typed.copy(profile = typed.profile + ("seats" to "twelve"))

        assertEquals(SignupAnswer.Text("twelve"), form.change(words)["seats"])
    }

    @Test
    fun anOptionalBoxNeverTickedOrTextNeverGivenIsNotSent() {
        val form = ProfileForm(ownFields(), AccountFixtures.words, AccountFixtures.profile())

        assertTrue(form.change(form.fields).isEmpty())
        assertEquals(0, form.changed(form.fields))
    }

    // Where the form ends

    @Test
    fun theSessionEndedHasTheQuietClockTheHeadingAndWhatToDo() {
        val content = draw(AccountState(AccountPage.Ended))

        assertEquals(said(AccountWordingKey.EXPIRED_TITLE), content.heading)
        assertEquals(said(AccountWordingKey.SESSION_EXPIRED), content.subtitle)
        assertEquals(ScreenMark(FormIcon.CLOCK, ScreenMark.Tone.QUIET), content.mark)
        assertNull(content.tabs)
        assertTrue(content.sections.isEmpty())
    }

    @Test
    fun signedOutEverywhereHasTheSuccessMarkTheHeadingAndWhatToDo() {
        val content = draw(AccountState(AccountPage.SignedOut))

        assertEquals(said(AccountWordingKey.SESSIONS_SIGNED_OUT_TITLE), content.heading)
        assertEquals(said(AccountWordingKey.SESSIONS_SIGNED_OUT_BODY), content.subtitle)
        assertEquals(ScreenMark(FormIcon.SIGN_OUT, ScreenMark.Tone.SUCCESS), content.mark)
    }

    @Test
    fun everyScreenHasTheFooterAndNoneACancel() {
        val config =
            FormFixtures.config(
                mapOf("native_passkeys_available" to true),
                branding =
                    mapOf("support_url" to "mailto:help@example.test", "attribution" to true),
            )
        val pages =
            changePages() +
                listOf(
                    AccountPage.Ended,
                    AccountPage.SignedOut,
                    AccountPage.Security(AccountFixtures.plain()),
                    AccountPage.Profile(ProfilePage(answered())),
                )

        for (page in pages) {
            val content =
                AccountScreens(
                        config = config,
                        words = AccountFixtures.words,
                        fields = FormFields(),
                        platform = FormPlatform(passkeys = true, webAuthn = true),
                        hasReturnUrl = true,
                        timeZone = utc,
                        data = AccountFixtures.held(listOf("totp")),
                    )
                    .describe(AccountState(page))

            assertNotNull("$page", content.footer)
            assertNull("$page", content.cancel)
            assertFalse("$page", content.toString().contains("action=Cancel"))
        }
    }

    companion object {
        internal fun changePages(): List<AccountPage> =
            listOf(
                AccountPage.Password(ChangeForm()),
                AccountPage.Email(EmailPage()),
                AccountPage.EmailCode(AccountFixtures.EMAIL),
                AccountPage.Linked(LinkedPage(LinkedPage.Action.LINK, "github", "GitHub")),
                AccountPage.Linked(LinkedPage(LinkedPage.Action.UNLINK, "l1", "Google")),
                AccountPage.StepUp(StepUpPage(AccountPurpose.Add)),
                AccountPage.FirstProof(FirstProofPage(AccountPurpose.Add)),
                AccountPage.AddMethod,
                AccountPage.AddTotp(TotpSetupPage(AccountFixtures.enrollment())),
                AccountPage.AddWebAuthn(passkey = true),
                AccountPage.AddWebAuthn(passkey = false),
                AccountPage.Codes(CodesPage(listOf("aaaa-bbbb"))),
                AccountPage.Confirm(ConfirmKind.SIGN_OUT_EVERYWHERE),
                AccountPage.Confirm(ConfirmKind.REVOKE_ALL_DEVICES),
            )
    }

    @Test
    fun twoStepKeyUnusable() {
        val off =
            AccountFixtures.plain()
                .copy(
                    security =
                        AccountFixtures.security(mapOf("second_factor_kinds" to listOf("webauthn")))
                )
        val on =
            AccountFixtures.full()
                .copy(
                    security =
                        AccountFixtures.security(
                            mapOf(
                                "two_step_enabled" to true,
                                "second_factor_kinds" to listOf("webauthn"),
                            )
                        )
                )
        val twoStep = { data: AccountOverview ->
            AccountScreens(
                    config = AccountFixtures.config(),
                    words = AccountFixtures.words,
                    fields = FormFields(),
                    platform = FormPlatform(passkeys = false, webAuthn = false),
                    hasReturnUrl = true,
                    timeZone = TimeZone.getTimeZone("UTC"),
                )
                .describe(AccountState(AccountPage.Security(data)))
                .sections
                .flatten()
                .filterIsInstance<Block.Section>()[1]
                .section
                .blocks
        }
        val empty = twoStep(off)
        val listed = twoStep(on).filterIsInstance<Block.Rows>().single()

        assertEquals(
            listOf(
                Block.EmptyState(
                    EmptyStateBlock(
                        icon = FormIcon.KEY,
                        title = AccountFixtures.words.get(AccountWordingKey.TWO_STEP_EMPTY_TITLE),
                        detail = AccountFixtures.words.get(AccountWordingKey.TWO_STEP_EMPTY_DETAIL),
                        action = null,
                    )
                )
            ),
            empty,
        )
        assertEquals(emptyList<SectionButton>(), listed.rows.footer?.actions)
    }
}
