pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        skipDefaultCheckout()
        
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                bat "git --version"
                bat "git status"
                bat "git branch"
            }
        }
    }
}
