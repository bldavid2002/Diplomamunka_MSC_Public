package com.example.runnerdata.ui.profile

import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.runnerdata.R
import com.example.runnerdata.databinding.FragmentProfileBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest

@AndroidEntryPoint
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding  = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewLifecycleOwner.lifecycleScope.launchWhenStarted {
            viewModel.currentWeight.collectLatest { weight ->
                Log.d("ProfileDebug", "Flow emitted weight: $weight")
                if (binding.etWeight.text.isNullOrEmpty()|| !binding.etWeight.hasFocus()) {
                    binding.etWeight.setText(weight.toString())
                    Log.d("ProfileDebug", "UI Updated to: $weight")
                }else{
                    Log.d("ProfileDebug", "UI Update blocked because user has focus")
                }
            }
        }

        binding.btnSave.setOnClickListener {
            val input = binding.etWeight.text.toString()
            viewModel.saveWeight(input)
        }

        binding.btnLogout.setOnClickListener {
            viewModel.logout()
            findNavController().navigate(R.id.action_profile_to_login)
        }


        viewLifecycleOwner.lifecycleScope.launchWhenStarted {
            viewModel.state.collectLatest { state ->
                binding.progressBar.isVisible = state is ProfileState.Loading
                binding.btnSave.isEnabled = state !is ProfileState.Loading

                when (state) {
                    is ProfileState.Success -> {
                        Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
                    }

                    is ProfileState.Error -> {
                        Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                    }

                    else -> Unit
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}