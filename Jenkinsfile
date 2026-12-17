pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        skipDefaultCheckout()
        
    }

    stages {
        stage('Checkout') {
            steps {
                bat "git --version"
                bat "git status"
                bat "git branch"
                bat 'git rev-parse HEAD'
            }
        }
    }
    post {
        cleanup {
            deleteDir()
        }
    }
}
