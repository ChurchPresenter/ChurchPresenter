package org.churchpresenter.showcontrol

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlin.reflect.KClass

/**
 * Writes an [Action] as a JSON object whose `type` is its `@SerialName`, and reads one back. A
 * `type` this build does not know -- or an object it cannot read -- comes back as
 * [Action.Unknown], which writes itself out unchanged, so a newer file survives an older build.
 * Fields an action does not have are ignored.
 */
object ActionSerializer : KSerializer<Action> {

    private val known: Map<KClass<out Action>, KSerializer<out Action>> = mapOf(
        Action.GoLive::class to Action.GoLive.serializer(),
        Action.ToPreview::class to Action.ToPreview.serializer(),
        Action.Take::class to Action.Take.serializer(),
        Action.Clear::class to Action.Clear.serializer(),
        Action.ClearAll::class to Action.ClearAll.serializer(),
        Action.ClearGroup::class to Action.ClearGroup.serializer(),
        Action.HoldScreen::class to Action.HoldScreen.serializer(),
        Action.Message::class to Action.Message.serializer(),
        Action.Prop::class to Action.Prop.serializer(),
        Action.LowerThird::class to Action.LowerThird.serializer(),
        Action.Timer::class to Action.Timer.serializer(),
        Action.Media::class to Action.Media.serializer(),
        Action.ObsScene::class to Action.ObsScene.serializer(),
        Action.AtemKey::class to Action.AtemKey.serializer(),
        Action.AtemMacro::class to Action.AtemMacro.serializer(),
        Action.CompanionPress::class to Action.CompanionPress.serializer(),
        Action.NextItem::class to Action.NextItem.serializer(),
        Action.Advance::class to Action.Advance.serializer(),
        Action.Retreat::class to Action.Retreat.serializer(),
        Action.SelectTab::class to Action.SelectTab.serializer(),
        Action.BibleOrder::class to Action.BibleOrder.serializer(),
        Action.CycleBible::class to Action.CycleBible.serializer(),
        Action.SwapBibles::class to Action.SwapBibles.serializer(),
        Action.SearchBible::class to Action.SearchBible.serializer(),
        Action.ShowPassage::class to Action.ShowPassage.serializer(),
        Action.ShowSong::class to Action.ShowSong.serializer(),
        Action.SearchSongs::class to Action.SearchSongs.serializer(),
        Action.SongSection::class to Action.SongSection.serializer(),
        Action.SongTitle::class to Action.SongTitle.serializer(),
        Action.SongLanguageOrder::class to Action.SongLanguageOrder.serializer(),
        Action.CycleSongLanguage::class to Action.CycleSongLanguage.serializer(),
        Action.FilterSongbook::class to Action.FilterSongbook.serializer(),
        Action.OpenPictures::class to Action.OpenPictures.serializer(),
        Action.ShowPictures::class to Action.ShowPictures.serializer(),
        Action.ShowPicture::class to Action.ShowPicture.serializer(),
        Action.StepPicture::class to Action.StepPicture.serializer(),
        Action.PlaySlideshow::class to Action.PlaySlideshow.serializer(),
        Action.PauseSlideshow::class to Action.PauseSlideshow.serializer(),
        Action.ToggleSlideshow::class to Action.ToggleSlideshow.serializer(),
        Action.OpenPresentation::class to Action.OpenPresentation.serializer(),
        Action.ShowPresentation::class to Action.ShowPresentation.serializer(),
        Action.GoToSlide::class to Action.GoToSlide.serializer(),
        Action.StepSlide::class to Action.StepSlide.serializer(),
        Action.PlayPresentation::class to Action.PlayPresentation.serializer(),
        Action.PausePresentation::class to Action.PausePresentation.serializer(),
        Action.TogglePresentation::class to Action.TogglePresentation.serializer(),
        Action.PresentationBlank::class to Action.PresentationBlank.serializer(),
        Action.ClearPresentation::class to Action.ClearPresentation.serializer(),
        Action.OpenMedia::class to Action.OpenMedia.serializer(),
        Action.ShowMedia::class to Action.ShowMedia.serializer(),
        Action.MediaVolume::class to Action.MediaVolume.serializer(),
        Action.MediaMute::class to Action.MediaMute.serializer(),
        Action.MediaSubtitles::class to Action.MediaSubtitles.serializer(),
        Action.MediaScale::class to Action.MediaScale.serializer(),
        Action.MediaLoop::class to Action.MediaLoop.serializer(),
        Action.MediaSeek::class to Action.MediaSeek.serializer(),
        Action.ShowAnnouncement::class to Action.ShowAnnouncement.serializer(),
        Action.AnnouncementTextColor::class to Action.AnnouncementTextColor.serializer(),
        Action.AnnouncementBackground::class to Action.AnnouncementBackground.serializer(),
        Action.AnnouncementPosition::class to Action.AnnouncementPosition.serializer(),
        Action.AnnouncementAlignment::class to Action.AnnouncementAlignment.serializer(),
        Action.AnnouncementAnimation::class to Action.AnnouncementAnimation.serializer(),
        Action.AnnouncementLoops::class to Action.AnnouncementLoops.serializer(),
        Action.AnnouncementShowFor::class to Action.AnnouncementShowFor.serializer(),
        Action.AnnouncementSpeed::class to Action.AnnouncementSpeed.serializer(),
        Action.AnnouncementFont::class to Action.AnnouncementFont.serializer(),
        Action.ResetAnnouncementTimer::class to Action.ResetAnnouncementTimer.serializer(),
        Action.StopOtherMacros::class to Action.StopOtherMacros.serializer(),
        Action.RunMacroInBackground::class to Action.RunMacroInBackground.serializer(),
        Action.OperatorNote::class to Action.OperatorNote.serializer(),
        Action.IfLive::class to Action.IfLive.serializer(),
        Action.GoToSection::class to Action.GoToSection.serializer(),
        Action.SongLine::class to Action.SongLine.serializer(),
        Action.ClearText::class to Action.ClearText.serializer(),
        Action.Blackout::class to Action.Blackout.serializer(),
        Action.ReleaseScreens::class to Action.ReleaseScreens.serializer(),
        Action.SelectRow::class to Action.SelectRow.serializer(),
        Action.HideLowerThird::class to Action.HideLowerThird.serializer(),
        Action.AtemCut::class to Action.AtemCut.serializer(),
        Action.AtemAuto::class to Action.AtemAuto.serializer(),
        Action.AtemPreview::class to Action.AtemPreview.serializer(),
        Action.ObsStream::class to Action.ObsStream.serializer(),
        Action.ObsRecord::class to Action.ObsRecord.serializer(),
        Action.HttpRequest::class to Action.HttpRequest.serializer(),
        Action.SendOsc::class to Action.SendOsc.serializer(),
        Action.SendMidi::class to Action.SendMidi.serializer(),
        Action.ShowWebPage::class to Action.ShowWebPage.serializer(),
        Action.ShowScene::class to Action.ShowScene.serializer(),
        Action.NextQuestion::class to Action.NextQuestion.serializer(),
        Action.ClearQuestion::class to Action.ClearQuestion.serializer(),
        Action.Captions::class to Action.Captions.serializer(),
        Action.FadeVolume::class to Action.FadeVolume.serializer(),
        Action.SwitchOutputProfile::class to Action.SwitchOutputProfile.serializer(),
        Action.SwitchOutput::class to Action.SwitchOutput.serializer(),
        Action.StepTab::class to Action.StepTab.serializer(),
        Action.OpenWindow::class to Action.OpenWindow.serializer(),
        Action.StepBible::class to Action.StepBible.serializer(),
        Action.TransposeChords::class to Action.TransposeChords.serializer(),
        Action.StepSongRow::class to Action.StepSongRow.serializer(),
        Action.AddToSchedule::class to Action.AddToSchedule.serializer(),
        Action.LoadSchedule::class to Action.LoadSchedule.serializer(),
        Action.ShowPictureFile::class to Action.ShowPictureFile.serializer(),
        Action.WaitForEvent::class to Action.WaitForEvent.serializer(),
        Action.PlaySound::class to Action.PlaySound.serializer(),
        Action.VmixFunction::class to Action.VmixFunction.serializer(),
        Action.AtemAux::class to Action.AtemAux.serializer(),
        Action.AtemTransition::class to Action.AtemTransition.serializer(),
        Action.WaitUntil::class to Action.WaitUntil.serializer(),
        Action.WaitForMediaEnd::class to Action.WaitForMediaEnd.serializer(),
        Action.WaitForOperator::class to Action.WaitForOperator.serializer(),
        Action.Repeat::class to Action.Repeat.serializer(),
        Action.PresentationLoop::class to Action.PresentationLoop.serializer(),
        Action.PreviousItem::class to Action.PreviousItem.serializer(),
        Action.Wait::class to Action.Wait.serializer(),
        Action.RunMacro::class to Action.RunMacro.serializer(),
    )

    private val byName = known.values.associateBy { it.descriptor.serialName }

    /** The names actions are stored by, one per type -- what a newer build must keep. */
    val typeNames: Set<String> get() = byName.keys

    private val lenient = Json { ignoreUnknownKeys = true }

    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun serialize(encoder: Encoder, value: Action) {
        val json = (encoder as? JsonEncoder ?: throw SerializationException("Actions are written as JSON")).json
        val obj = when (value) {
            is Action.Unknown -> value.json
            else -> {
                @Suppress("UNCHECKED_CAST") // `known` pairs each class with its own serializer
                val serializer = known.getValue(value::class) as KSerializer<Action>
                val fields = json.encodeToJsonElement(serializer, value).jsonObject
                JsonObject(mapOf(TYPE to JsonPrimitive(serializer.descriptor.serialName)) + fields)
            }
        }
        encoder.encodeJsonElement(obj)
    }

    override fun deserialize(decoder: Decoder): Action {
        val input = decoder as? JsonDecoder ?: throw SerializationException("Actions are read from JSON")
        val obj = input.decodeJsonElement() as? JsonObject ?: throw SerializationException("An action is an object")
        return try {
            // A `type` that is not a string -- an object, an array -- is as unknown as a name this
            // build has never heard of; reading it throws, so it is read inside the catch.
            val serializer = (obj[TYPE] as? JsonPrimitive)?.contentOrNull?.let(byName::get)
                ?: return Action.Unknown(obj)
            lenient.decodeFromJsonElement(serializer, JsonObject(obj - TYPE))
        } catch (_: SerializationException) {
            Action.Unknown(obj)
        } catch (_: IllegalArgumentException) {
            Action.Unknown(obj)
        }
    }

    private const val TYPE = "type"
}
