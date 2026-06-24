import React, { useState } from 'react';
import axios from 'axios';
import './PRReviewForm.css';

const PRReviewForm = () => {
  const [formData, setFormData] = useState({
    prUrl: '',
    githubToken: '',
    openaiKey: ''
  });
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');

  const handleChange = (e) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value
    });
  };

  const extractPRDetails = (prUrl) => {
    // Extract owner, repo, and PR number from GitHub URL
    const match = prUrl.match(/github\.com\/([^\/]+)\/([^\/]+)\/pull\/(\d+)/);
    if (match) {
      return {
        owner: match[1],
        repo: match[2],
        prNumber: parseInt(match[3])
      };
    }
    return null;
  };



  const handleSubmit = async (e) => {
  e.preventDefault();
  setLoading(true);
  setError('');
  setResult(null);

  try {
    const prDetails = extractPRDetails(formData.prUrl);
    if (!prDetails) {
      throw new Error('Invalid GitHub PR URL format. Use: https://github.com/owner/repo/pull/123');
    }

    // ✅ YEH NAYA API CALL ADD KARO:
    const response = await axios.post('http://localhost:8124/webhook/review', {
      prUrl: formData.prUrl,
      githubToken: formData.githubToken,  // Optional for now
      openaiKey: formData.openaiKey       // Optional for now
    });

    setResult(response.data);
    
  } catch (err) {
    const errorMessage = err.response && err.response.data && err.response.data.message 
      ? err.response.data.message 
      : err.message 
      ? err.message 
      : 'Something went wrong';
    
    setError(errorMessage);
  } finally {
    setLoading(false);
  }
};

  return (
    <div className="pr-review-container">
      <div className="pr-review-card">
        <h1> UPYOG PR Reviewer</h1>
        {/* <p className="subtitle">Get AI-powered code reviews for your GitHub Pull Requests</p> */}
        
        <form onSubmit={handleSubmit} className="pr-review-form">
          <div className="form-group">
            <label htmlFor="prUrl">GitHub PR URL *</label>
            <input
              type="url"
              id="prUrl"
              name="prUrl"
              value={formData.prUrl}
              onChange={handleChange}
              placeholder="https://github.com/owner/repo/pull/123"
              required
              className="form-input"
            />
            {/* <small className="help-text">
             // Format: https://github.com/owner/repository/pull/123
            </small> */}
          </div>

          <div className="form-group">
            <label htmlFor="githubToken">GitHub Personal Access Token *</label>
            <input
              type="password"
              id="githubToken"
              name="githubToken"
              value={formData.githubToken}
              onChange={handleChange}
              placeholder=""
              required
              className="form-input"
            />
            {/* <small className="help-text">
              <a 
                href="https://github.com/settings/tokens" 
                target="_blank" 
                rel="noopener noreferrer"
              >
                Create token here
              </a> (需要 repo scope)
            </small> */}
          </div>

          <div className="form-group">
            <label htmlFor="openaiKey">OpenAI API Key *</label>
            <input
              type="password"
              id="openaiKey"
              name="openaiKey"
              value={formData.openaiKey}
              onChange={handleChange}
              placeholder="sk-xxxxxxxxxxxxxxxxxxxxxxxx"
              required
              className="form-input"
            />
            {/* <small className="help-text">
              Get your API key from <a href="https://platform.openai.com/api-keys" target="_blank" rel="noopener noreferrer">OpenAI</a>
            </small> */}
          </div>

          <button 
            type="submit" 
            disabled={loading}
            className="submit-button"
          >
            {loading ? (
              <>
                <span className="spinner"></span>
                Analyzing PR...
              </>
            ) : (
              ' Review PR'
            )}
          </button>
        </form>

        {/* Error Display */}
        {error && (
          <div className="error-message">
            <h3>❌ Error</h3>
            <p>{error}</p>
          </div>
        )}

        {/* Result Display */}
        {result && (
          <div className="result-section">
            <h3>✅ Review Completed</h3>
            <div className="result-stats">
              <p><strong>Files Processed:</strong> {result.processedFiles}</p>
              <p><strong>Comments Generated:</strong> {result.totalComments}</p>
              <p><strong>Status:</strong> {result.status}</p>
            </div>
            
            {result.prUrl && (
              <div className="pr-link">
                <a href={result.prUrl} target="_blank" rel="noopener noreferrer">
                  🔗 View PR on GitHub
                </a>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
};

export default PRReviewForm;