package com.example.appcrud.core.hardware.audio.domain.usecase

import com.example.appcrud.core.hardware.audio.domain.repository.AudioRepository
import javax.inject.Inject

class DeleteAudioRecordingUseCase @Inject constructor(
    private val audioRepository: AudioRepository,
) {
    operator fun invoke(filePath: String): Result<Boolean> =
        audioRepository.deleteRecording(filePath)
}
